const express = require('express');
const { getPool } = require('../db');
const { authRequired } = require('../middleware/auth');
const { asyncHandler } = require('../util');
const { proximoCodigo } = require('../db');

const router = express.Router();
router.use(authRequired);

// GET /api/veiculos            (todos, com nome do cliente)
// GET /api/veiculos?clienteId=1
router.get(
  '/',
  asyncHandler(async (req, res) => {
    const { clienteId } = req.query;
    let sql =
      'SELECT v.*, c.nome AS cliente_nome FROM veiculo v ' +
      'JOIN cliente c ON c.id = v.cliente_id';
    const params = [];
    if (clienteId) {
      sql += ' WHERE v.cliente_id = ?';
      params.push(clienteId);
    }
    sql += ' ORDER BY v.modelo ASC';
    const [rows] = await getPool().query(sql, params);
    res.json(rows);
  })
);

// GET /api/veiculos/:id
router.get(
  '/:id',
  asyncHandler(async (req, res) => {
    const [rows] = await getPool().query(
      'SELECT v.*, c.nome AS cliente_nome FROM veiculo v JOIN cliente c ON c.id = v.cliente_id WHERE v.id = ?',
      [req.params.id]
    );
    if (rows.length === 0) return res.status(404).json({ error: 'Veículo não encontrado.' });
    res.json(rows[0]);
  })
);

// POST /api/veiculos
router.post(
  '/',
  asyncHandler(async (req, res) => {
    const { cliente_id, marca = '', modelo = '', placa = '', ano = '', cor = '' } = req.body || {};
    if (!cliente_id) return res.status(400).json({ error: 'Selecione o cliente.' });
    const codigo = await proximoCodigo('veiculo');
    const [r] = await getPool().query(
      'INSERT INTO veiculo (codigo, cliente_id, marca, modelo, placa, ano, cor) VALUES (?, ?, ?, ?, ?, ?, ?)',
      [codigo, cliente_id, marca, modelo, placa, ano, cor]
    );
    const [rows] = await getPool().query('SELECT * FROM veiculo WHERE id = ?', [r.insertId]);
    res.status(201).json(rows[0]);
  })
);

// PUT /api/veiculos/:id
router.put(
  '/:id',
  asyncHandler(async (req, res) => {
    const { cliente_id, marca = '', modelo = '', placa = '', ano = '', cor = '' } = req.body || {};
    await getPool().query(
      'UPDATE veiculo SET cliente_id = ?, marca = ?, modelo = ?, placa = ?, ano = ?, cor = ? WHERE id = ?',
      [cliente_id, marca, modelo, placa, ano, cor, req.params.id]
    );
    const [rows] = await getPool().query('SELECT * FROM veiculo WHERE id = ?', [req.params.id]);
    if (rows.length === 0) return res.status(404).json({ error: 'Veículo não encontrado.' });
    res.json(rows[0]);
  })
);

// DELETE /api/veiculos/:id
router.delete(
  '/:id',
  asyncHandler(async (req, res) => {
    await getPool().query('DELETE FROM veiculo WHERE id = ?', [req.params.id]);
    res.json({ ok: true });
  })
);

module.exports = router;
