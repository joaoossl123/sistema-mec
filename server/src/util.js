const crypto = require('node:crypto');
const os = require('node:os');
const config = require('./config');

/**
 * Escolhe o melhor IPv4 de rede local (LAN) para montar links acessíveis pelo
 * celular. Prioriza Wi-Fi/Ethernet reais e penaliza adaptadores virtuais
 * (VirtualBox, Hyper-V, VMware, etc.) e a rede padrão 192.168.56.x.
 */
function lanIp() {
  const ifaces = os.networkInterfaces();
  const cands = [];
  for (const [nome, arr] of Object.entries(ifaces)) {
    for (const ni of arr || []) {
      if (ni.family !== 'IPv4' || ni.internal) continue;
      if (/^169\.254\./.test(ni.address)) continue; // APIPA (sem rede)
      cands.push({ nome, address: ni.address });
    }
  }
  if (cands.length === 0) return 'localhost';

  const score = (c) => {
    let s = 0;
    const n = c.nome.toLowerCase();
    if (/(wi-?fi|wireless|wlan)/.test(n)) s += 50;
    else if (/(ethernet|eth\d|^en|local)/.test(n)) s += 40;
    if (/(virtualbox|vmware|hyper-v|vethernet|default switch|bluetooth|docker|wsl|tap|tun)/.test(n)) s -= 100;
    if (/^192\.168\.56\./.test(c.address)) s -= 60; // rede padrão do VirtualBox
    if (/^192\.168\./.test(c.address)) s += 10;
    else if (/^10\./.test(c.address)) s += 8;
    else if (/^172\.(1[6-9]|2\d|3[01])\./.test(c.address)) s += 5;
    return s;
  };
  cands.sort((a, b) => score(b) - score(a));
  return cands[0].address;
}

/**
 * Monta a URL base pública para links enviados a clientes/mecânicos.
 * Prioridade: PUBLIC_BASE_URL (se não for localhost) -> host da requisição
 * (se não for localhost) -> IP da LAN + porta. Assim o link abre no celular.
 */
function publicBaseUrl(req) {
  const ehLocal = (s) => /localhost|127\.0\.0\.1/.test(s || '');
  const env = process.env.PUBLIC_BASE_URL;
  if (env && !ehLocal(env)) return env.replace(/\/$/, '');
  const host = req && req.get ? req.get('host') : '';
  if (host && !ehLocal(host)) return `${(req && req.protocol) || 'http'}://${host}`;
  return `http://${lanIp()}:${config.port}`;
}

/**
 * Envolve um handler async e encaminha erros para o middleware de erro do Express.
 */
function asyncHandler(fn) {
  return (req, res, next) => Promise.resolve(fn(req, res, next)).catch(next);
}

/** Token aleatório url-safe usado nos links públicos de aprovação. */
function randomToken(bytes = 24) {
  return crypto.randomBytes(bytes).toString('base64url');
}

/** Valida o formato de um e-mail. Vazio é considerado inválido (use quando obrigatório). */
function isValidEmail(email) {
  const t = String(email == null ? '' : email).trim();
  if (!t || t.length > 160) return false;
  return /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(t);
}

/** Data/hora atual em formato brasileiro "dd/MM/yyyy HH:mm". */
function agoraBr() {
  const d = new Date();
  const p = (n) => String(n).padStart(2, '0');
  return `${p(d.getDate())}/${p(d.getMonth() + 1)}/${d.getFullYear()} ${p(d.getHours())}:${p(
    d.getMinutes()
  )}`;
}

module.exports = { asyncHandler, randomToken, agoraBr, publicBaseUrl, lanIp, isValidEmail };
