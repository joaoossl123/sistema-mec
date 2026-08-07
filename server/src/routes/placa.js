const express = require('express');
const cheerio = require('cheerio');
const { execFile } = require('node:child_process');
const { authRequired } = require('../middleware/auth');
const { asyncHandler } = require('../util');

const router = express.Router();

const BASE = 'https://www.keplaca.com/placa';
// Mesmo User-Agent móvel usado pelo app Android (ajuda a passar pela proteção do site).
const CHROME_UA =
  'Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 ' +
  '(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36';

// Cabeçalhos que imitam uma navegação real de navegador (reduz bloqueio 403 do Cloudflare).
const BROWSER_HEADERS = {
  'User-Agent': CHROME_UA,
  Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8',
  'Accept-Language': 'pt-BR,pt;q=0.9,en;q=0.8',
  'Upgrade-Insecure-Requests': '1',
  'sec-ch-ua': '"Not_A Brand";v="8", "Chromium";v="120", "Google Chrome";v="120"',
  'sec-ch-ua-mobile': '?1',
  'sec-ch-ua-platform': '"Android"',
  'Sec-Fetch-Dest': 'document',
  'Sec-Fetch-Mode': 'navigate',
  'Sec-Fetch-Site': 'none',
  'Sec-Fetch-User': '?1',
  Referer: 'https://www.keplaca.com/',
};

function normalizarPlaca(placa) {
  return String(placa || '').trim().toUpperCase().replace(/-/g, '').replace(/\s/g, '');
}

function isPlacaFormatoBr(placa) {
  if (placa.length !== 7) return false;
  const mercosul = /^[A-Z]{3}[0-9][A-Z][0-9]{2}$/;
  const antiga = /^[A-Z]{3}[0-9]{4}$/;
  return mercosul.test(placa) || antiga.test(placa);
}

function normalizeLabel(raw) {
  return String(raw || '').toLowerCase().trim().replace(/:$/, '').trim();
}

/** Lê a tabela de detalhes (table.fipeTablePriceDetail), igual ao app Android. */
function parseDetailTable($) {
  const table = $('table.fipeTablePriceDetail').first();
  if (!table.length) return null;
  const map = {};
  table.find('tr').each((_, tr) => {
    const cells = $(tr).find('td');
    if (cells.length < 2) return;
    const key = normalizeLabel($(cells[0]).text());
    const value = $(cells[1]).text().trim();
    if (key && value) map[key] = value;
  });
  const marca = map['marca'] || '';
  const modelo = map['modelo'] || '';
  const ano = map['ano'] || map['ano modelo'] || '';
  const cor = map['cor'] || '';
  if (!marca && !modelo) return null;
  return { marca, modelo, ano, cor };
}

/** Fallback: extrai da og:description ("...corresponde a carro X de cor Y registrado..."). */
function parseFromMeta($) {
  const desc = $('meta[property="og:description"]').attr('content')?.trim();
  if (!desc) return null;
  const m = desc.match(/corresponde a carro\s+(.+?)\s+de cor\s+(.+?)\s+registrado/i);
  if (!m) return null;
  const vehicleChunk = (m[1] || '').trim();
  const cor = (m[2] || '').trim();
  if (!vehicleChunk) return null;

  let marcaModelo = vehicleChunk;
  let ano = '';
  const yearTail = vehicleChunk.match(/(.+?)\s+(\d{4})$/);
  if (yearTail) {
    marcaModelo = (yearTail[1] || '').trim();
    ano = (yearTail[2] || '').trim();
  }
  const parts = marcaModelo.split(' - ');
  const marca = (parts[0] || marcaModelo).trim();
  const modelo = (parts[1] || '').trim();
  if (!marca && !modelo) return null;
  return { marca, modelo: modelo || marca, ano, cor };
}

function pareceBloqueio(html) {
  return /cf-error-details/i.test(html) || /<title>\s*Attention Required!/i.test(html) || /Just a moment/i.test(html);
}

/** Busca o HTML via fetch nativo (rápido) e, se for bloqueado, cai para o curl do sistema. */
async function fetchViaFetch(url) {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 25000);
  try {
    const resp = await fetch(url, { signal: controller.signal, redirect: 'follow', headers: BROWSER_HEADERS });
    const html = await resp.text();
    return { status: resp.status, html };
  } finally {
    clearTimeout(timeout);
  }
}

/**
 * Fallback usando o curl do sistema. O curl tem um "fingerprint" TLS que costuma
 * passar pela proteção anti-bot (Cloudflare) que bloqueia o cliente HTTP do Node.
 */
function fetchViaCurl(url) {
  return new Promise((resolve) => {
    const args = ['-s', '-L', '--compressed', '--max-time', '25', '-A', CHROME_UA];
    for (const [k, v] of Object.entries(BROWSER_HEADERS)) {
      if (k === 'User-Agent') continue;
      args.push('-H', `${k}: ${v}`);
    }
    args.push('-w', '\n__STATUS__:%{http_code}', url);
    execFile('curl', args, { maxBuffer: 8 * 1024 * 1024, windowsHide: true }, (err, stdout) => {
      if (err && !stdout) return resolve({ status: 0, html: '', error: err });
      const out = String(stdout || '');
      const idx = out.lastIndexOf('\n__STATUS__:');
      let status = 0;
      let html = out;
      if (idx >= 0) {
        status = Number.parseInt(out.slice(idx + '\n__STATUS__:'.length).trim(), 10) || 0;
        html = out.slice(0, idx);
      }
      resolve({ status, html });
    });
  });
}

async function obterHtml(url) {
  // 1) fetch nativo (funciona em rede aberta / outros SOs).
  try {
    const r = await fetchViaFetch(url);
    if (r.status === 200 && !pareceBloqueio(r.html)) return r;
  } catch (e) { /* tenta curl abaixo */ }
  // 2) curl do sistema (passa pelo Cloudflare na maioria dos casos).
  return fetchViaCurl(url);
}

// GET /api/placa/:placa  -> { marca, modelo, ano, cor }
router.get(
  '/:placa',
  authRequired,
  asyncHandler(async (req, res) => {
    const placa = normalizarPlaca(req.params.placa);
    if (!placa || !isPlacaFormatoBr(placa)) {
      return res.status(400).json({ error: 'Informe uma placa válida (ex.: ABC1234 ou ABC1D23).' });
    }

    const url = `${BASE}/${encodeURIComponent(placa)}`;
    let html;
    try {
      const r = await obterHtml(url);
      html = r.html || '';
      if (r.status !== 200) {
        return res.status(502).json({ error: `Consulta indisponível (HTTP ${r.status || 'sem resposta'}). Tente novamente.` });
      }
      if (pareceBloqueio(html)) {
        return res.status(502).json({
          error: 'O site de consulta bloqueou o acesso automático. Tente mais tarde ou informe os dados manualmente.',
        });
      }
    } catch (e) {
      return res.status(502).json({ error: `Falha de rede ao consultar a placa: ${e.name || 'erro'}.` });
    }

    const $ = cheerio.load(html);
    const result = parseDetailTable($) || parseFromMeta($);
    if (!result || (!result.marca && !result.modelo)) {
      return res.status(404).json({ error: 'Placa não encontrada ou página sem dados do veículo.' });
    }
    res.json({ placa, ...result });
  })
);

module.exports = { router };
