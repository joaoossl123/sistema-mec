const express = require('express');
const { getPool } = require('../db');
const { authRequired } = require('../middleware/auth');
const { asyncHandler, agoraBr } = require('../util');
const { proximoCodigo } = require('../db');

const router = express.Router();
router.use(authRequired);

const STATUS_FINALIZADA = 'FINALIZADA';

/**
 * Recalcula e persiste o valor_total da OS considerando apenas os itens
 * aprovados (serviços + peças*qtd). Itens removidos pelo cliente não contam.
 */
async function recalcularTotal(osId) {
  const pool = getPool();
  const [[serv]] = await pool.query(
    'SELECT COALESCE(SUM(valor),0) AS total FROM servico WHERE os_id = ? AND aprovado = 1',
    [osId]
  );
  const [[pec]] = await pool.query(
    'SELECT COALESCE(SUM(quantidade * valor),0) AS total FROM peca WHERE os_id = ? AND aprovado = 1',
    [osId]
  );
  const total = Number(serv.total) + Number(pec.total);
  await pool.query('UPDATE ordem_servico SET valor_total = ? WHERE id = ?', [total, osId]);
  return total;
}

/** Monta a OS completa (cabeçalho + cliente/veículo + serviços + peças + vistorias). */
async function montarOsCompleta(osId) {
  const pool = getPool();
  const [rows] = await pool.query(
    `SELECT os.*, c.nome AS cliente_nome, c.telefone AS cliente_telefone, c.email AS cliente_email,
            v.marca, v.modelo, v.placa, v.ano, v.cor
       FROM ordem_servico os
       JOIN cliente c ON c.id = os.cliente_id
       JOIN veiculo v ON v.id = os.veiculo_id
      WHERE os.id = ?`,
    [osId]
  );
  if (rows.length === 0) return null;
  const os = rows[0];
  const [servicos] = await pool.query('SELECT * FROM servico WHERE os_id = ? ORDER BY id', [osId]);
  const [pecas] = await pool.query('SELECT * FROM peca WHERE os_id = ? ORDER BY id', [osId]);
  const [vistorias] = await pool.query(
    'SELECT * FROM vistoria WHERE os_id = ? ORDER BY id',
    [osId]
  );
  os.servicos = servicos;
  os.pecas = pecas;
  os.vistorias = vistorias;
  return os;
}

// GET /api/ordens
router.get(
  '/',
  asyncHandler(async (req, res) => {
    const [rows] = await getPool().query(
      `SELECT os.*, c.nome AS cliente_nome, v.marca, v.modelo, v.placa
         FROM ordem_servico os
         JOIN cliente c ON c.id = os.cliente_id
         JOIN veiculo v ON v.id = os.veiculo_id
        ORDER BY os.id DESC`
    );
    res.json(rows);
  })
);

// GET /api/ordens/:id  (completa)
router.get(
  '/:id',
  asyncHandler(async (req, res) => {
    const os = await montarOsCompleta(req.params.id);
    if (!os) return res.status(404).json({ error: 'OS não encontrada.' });
    res.json(os);
  })
);

// POST /api/ordens
router.post(
  '/',
  asyncHandler(async (req, res) => {
    const {
      cliente_id,
      veiculo_id,
      data = agoraBr(),
      status = 'ABERTA',
      descricao = '',
    } = req.body || {};
    if (!cliente_id || !veiculo_id) {
      return res.status(400).json({ error: 'Informe cliente e veículo.' });
    }
    const codigo = await proximoCodigo('ordem_servico');
    const [r] = await getPool().query(
      'INSERT INTO ordem_servico (codigo, cliente_id, veiculo_id, data, status, descricao) VALUES (?, ?, ?, ?, ?, ?)',
      [codigo, cliente_id, veiculo_id, data, status, descricao]
    );
    const os = await montarOsCompleta(r.insertId);
    res.status(201).json(os);
  })
);

// PUT /api/ordens/:id  (cabeçalho)
router.put(
  '/:id',
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const [rows] = await pool.query('SELECT * FROM ordem_servico WHERE id = ?', [req.params.id]);
    if (rows.length === 0) return res.status(404).json({ error: 'OS não encontrada.' });
    const cur = rows[0];
    const {
      status = cur.status,
      descricao = cur.descricao,
      pago = cur.pago,
      data = cur.data,
    } = req.body || {};
    await pool.query(
      'UPDATE ordem_servico SET status = ?, descricao = ?, pago = ?, data = ? WHERE id = ?',
      [status, descricao, pago ? 1 : 0, data, req.params.id]
    );
    const os = await montarOsCompleta(req.params.id);
    res.json(os);
  })
);

// DELETE /api/ordens/:id
router.delete(
  '/:id',
  asyncHandler(async (req, res) => {
    await getPool().query('DELETE FROM ordem_servico WHERE id = ?', [req.params.id]);
    res.json({ ok: true });
  })
);

// ---------- Serviços ----------
router.post(
  '/:id/servicos',
  asyncHandler(async (req, res) => {
    const { descricao = '', valor = 0 } = req.body || {};
    await getPool().query('INSERT INTO servico (os_id, descricao, valor) VALUES (?, ?, ?)', [
      req.params.id,
      descricao,
      valor,
    ]);
    await recalcularTotal(req.params.id);
    res.status(201).json(await montarOsCompleta(req.params.id));
  })
);

router.delete(
  '/:id/servicos/:servicoId',
  asyncHandler(async (req, res) => {
    await getPool().query('DELETE FROM servico WHERE id = ? AND os_id = ?', [
      req.params.servicoId,
      req.params.id,
    ]);
    await recalcularTotal(req.params.id);
    res.json(await montarOsCompleta(req.params.id));
  })
);

// ---------- Peças ----------
router.post(
  '/:id/pecas',
  asyncHandler(async (req, res) => {
    const { descricao = '', quantidade = 1, valor = 0 } = req.body || {};
    await getPool().query(
      'INSERT INTO peca (os_id, descricao, quantidade, valor) VALUES (?, ?, ?, ?)',
      [req.params.id, descricao, quantidade, valor]
    );
    await recalcularTotal(req.params.id);
    res.status(201).json(await montarOsCompleta(req.params.id));
  })
);

router.delete(
  '/:id/pecas/:pecaId',
  asyncHandler(async (req, res) => {
    await getPool().query('DELETE FROM peca WHERE id = ? AND os_id = ?', [
      req.params.pecaId,
      req.params.id,
    ]);
    await recalcularTotal(req.params.id);
    res.json(await montarOsCompleta(req.params.id));
  })
);

module.exports = { router, recalcularTotal, montarOsCompleta, STATUS_FINALIZADA };
