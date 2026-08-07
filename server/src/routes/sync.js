const express = require('express');
const { getPool, reservarCodigos } = require('../db');
const { authRequired } = require('../middleware/auth');
const { asyncHandler, agoraBr, isValidEmail } = require('../util');
const { recalcularTotal } = require('./ordens');

const router = express.Router();
router.use(authRequired);

const ENTIDADES = new Set(['cliente', 'veiculo', 'ordem_servico']);

// POST /api/sync/reservar  { entidade, quantidade }
// Reserva um bloco de códigos para o dispositivo usar (inclusive offline).
router.post(
  '/reservar',
  asyncHandler(async (req, res) => {
    const entidade = String(req.body?.entidade || '');
    const quantidade = Number(req.body?.quantidade || 1);
    if (!ENTIDADES.has(entidade)) {
      return res.status(400).json({ error: 'Entidade inválida. Use cliente, veiculo ou ordem_servico.' });
    }
    if (quantidade < 1 || quantidade > 1000) {
      return res.status(400).json({ error: 'Quantidade deve ser entre 1 e 1000.' });
    }
    const r = await reservarCodigos(entidade, quantidade);
    res.json({ entidade, ...r });
  })
);

// ---- Upserts idempotentes por código (não duplicam ao reenviar) ----

async function upsertCliente(pool, c) {
  const codigo = Number(c.codigo);
  if (!codigo) throw Object.assign(new Error('codigo do cliente é obrigatório.'), { status: 400 });
  if (c.email && !isValidEmail(c.email)) throw Object.assign(new Error('E-mail do cliente inválido.'), { status: 400 });
  const dados = [c.nome || '', c.telefone || '', c.email || '', c.observacao || ''];
  const [ex] = await pool.query('SELECT id FROM cliente WHERE codigo = ?', [codigo]);
  if (ex.length) {
    await pool.query('UPDATE cliente SET nome=?, telefone=?, email=?, observacao=? WHERE codigo=?', [...dados, codigo]);
    return ex[0].id;
  }
  const [r] = await pool.query('INSERT INTO cliente (codigo, nome, telefone, email, observacao) VALUES (?,?,?,?,?)', [codigo, ...dados]);
  return r.insertId;
}

async function upsertVeiculo(pool, v) {
  const codigo = Number(v.codigo);
  if (!codigo) throw Object.assign(new Error('codigo do veículo é obrigatório.'), { status: 400 });
  const [cli] = await pool.query('SELECT id FROM cliente WHERE codigo = ?', [Number(v.cliente_codigo)]);
  if (!cli.length) throw Object.assign(new Error('cliente_codigo do veículo não encontrado.'), { status: 400 });
  const clienteId = cli[0].id;
  const dados = [clienteId, v.marca || '', v.modelo || '', v.placa || '', v.ano || '', v.cor || ''];
  const [ex] = await pool.query('SELECT id FROM veiculo WHERE codigo = ?', [codigo]);
  if (ex.length) {
    await pool.query('UPDATE veiculo SET cliente_id=?, marca=?, modelo=?, placa=?, ano=?, cor=? WHERE codigo=?', [...dados, codigo]);
    return ex[0].id;
  }
  const [r] = await pool.query('INSERT INTO veiculo (codigo, cliente_id, marca, modelo, placa, ano, cor) VALUES (?,?,?,?,?,?,?)', [codigo, ...dados]);
  return r.insertId;
}

async function upsertOrdem(pool, o) {
  const codigo = Number(o.codigo);
  if (!codigo) throw Object.assign(new Error('codigo da OS é obrigatório.'), { status: 400 });
  const [cli] = await pool.query('SELECT id FROM cliente WHERE codigo = ?', [Number(o.cliente_codigo)]);
  const [vei] = await pool.query('SELECT id FROM veiculo WHERE codigo = ?', [Number(o.veiculo_codigo)]);
  if (!cli.length || !vei.length) throw Object.assign(new Error('cliente/veículo da OS não encontrado (sincronize-os antes).'), { status: 400 });
  const clienteId = cli[0].id;
  const veiculoId = vei[0].id;

  const cab = [clienteId, veiculoId, o.data || agoraBr(), o.status || 'ABERTA', o.descricao || '', o.pago ? 1 : 0];
  const [ex] = await pool.query('SELECT id FROM ordem_servico WHERE codigo = ?', [codigo]);
  let osId;
  if (ex.length) {
    osId = ex[0].id;
    await pool.query('UPDATE ordem_servico SET cliente_id=?, veiculo_id=?, data=?, status=?, descricao=?, pago=? WHERE codigo=?', [...cab, codigo]);
  } else {
    const [r] = await pool.query('INSERT INTO ordem_servico (codigo, cliente_id, veiculo_id, data, status, descricao, pago) VALUES (?,?,?,?,?,?,?)', [codigo, ...cab]);
    osId = r.insertId;
  }

  // Itens da OS: o cliente que envia é a fonte da verdade (substitui).
  if (Array.isArray(o.servicos)) {
    await pool.query('DELETE FROM servico WHERE os_id=?', [osId]);
    for (const s of o.servicos) {
      await pool.query('INSERT INTO servico (os_id, descricao, valor, aprovado) VALUES (?,?,?,?)', [osId, s.descricao || '', Number(s.valor) || 0, s.aprovado === 0 ? 0 : 1]);
    }
  }
  if (Array.isArray(o.pecas)) {
    await pool.query('DELETE FROM peca WHERE os_id=?', [osId]);
    for (const p of o.pecas) {
      await pool.query('INSERT INTO peca (os_id, descricao, quantidade, valor, aprovado) VALUES (?,?,?,?,?)', [osId, p.descricao || '', Number(p.quantidade) || 1, Number(p.valor) || 0, p.aprovado === 0 ? 0 : 1]);
    }
  }
  // OBS.: vistorias/checklist NÃO são substituídas aqui (são gerenciadas pelos
  // links do mecânico, com fotos), para não apagar dados do servidor.
  await recalcularTotal(osId);
  return osId;
}

// POST /api/sync/cliente | /veiculo | /ordem  -> upsert individual
router.post('/cliente', asyncHandler(async (req, res) => {
  const id = await upsertCliente(getPool(), req.body || {});
  const [[row]] = await getPool().query('SELECT * FROM cliente WHERE id = ?', [id]);
  res.json(row);
}));

router.post('/veiculo', asyncHandler(async (req, res) => {
  const id = await upsertVeiculo(getPool(), req.body || {});
  const [[row]] = await getPool().query('SELECT * FROM veiculo WHERE id = ?', [id]);
  res.json(row);
}));

router.post('/ordem', asyncHandler(async (req, res) => {
  const id = await upsertOrdem(getPool(), req.body || {});
  const [[row]] = await getPool().query('SELECT * FROM ordem_servico WHERE id = ?', [id]);
  res.json(row);
}));

// POST /api/sync/push  { clientes:[], veiculos:[], ordens:[] }
// Envia tudo de uma vez, na ordem correta. Idempotente (upsert por código).
router.post(
  '/push',
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const { clientes = [], veiculos = [], ordens = [] } = req.body || {};
    let nc = 0;
    let nv = 0;
    let no = 0;
    for (const c of clientes) { await upsertCliente(pool, c); nc++; }
    for (const v of veiculos) { await upsertVeiculo(pool, v); nv++; }
    for (const o of ordens) { await upsertOrdem(pool, o); no++; }
    res.json({ ok: true, clientes: nc, veiculos: nv, ordens: no });
  })
);

module.exports = { router };
