const express = require('express');
const { getPool } = require('../db');
const { authRequired } = require('../middleware/auth');
const { asyncHandler, isValidEmail } = require('../util');
const { proximoCodigo } = require('../db');

const router = express.Router();
router.use(authRequired);

// GET /api/clientes
router.get(
  '/',
  asyncHandler(async (req, res) => {
    const [rows] = await getPool().query('SELECT * FROM cliente ORDER BY nome ASC');
    res.json(rows);
  })
);

// GET /api/clientes/:id
router.get(
  '/:id',
  asyncHandler(async (req, res) => {
    const [rows] = await getPool().query('SELECT * FROM cliente WHERE id = ?', [req.params.id]);
    if (rows.length === 0) return res.status(404).json({ error: 'Cliente não encontrado.' });
    res.json(rows[0]);
  })
);

// POST /api/clientes
router.post(
  '/',
  asyncHandler(async (req, res) => {
    const { nome, telefone = '', email = '', observacao = '' } = req.body || {};
    if (!nome || !String(nome).trim()) {
      return res.status(400).json({ error: 'O nome do cliente é obrigatório.' });
    }
    if (email && !isValidEmail(email)) {
      return res.status(400).json({ error: 'E-mail do cliente inválido.' });
    }
    const codigo = await proximoCodigo('cliente');
    const [r] = await getPool().query(
      'INSERT INTO cliente (codigo, nome, telefone, email, observacao) VALUES (?, ?, ?, ?, ?)',
      [codigo, nome.trim(), telefone, email, observacao]
    );
    const [rows] = await getPool().query('SELECT * FROM cliente WHERE id = ?', [r.insertId]);
    res.status(201).json(rows[0]);
  })
);

// PUT /api/clientes/:id
router.put(
  '/:id',
  asyncHandler(async (req, res) => {
    const { nome, telefone = '', email = '', observacao = '' } = req.body || {};
    if (!nome || !String(nome).trim()) {
      return res.status(400).json({ error: 'O nome do cliente é obrigatório.' });
    }
    if (email && !isValidEmail(email)) {
      return res.status(400).json({ error: 'E-mail do cliente inválido.' });
    }
    await getPool().query(
      'UPDATE cliente SET nome = ?, telefone = ?, email = ?, observacao = ? WHERE id = ?',
      [nome.trim(), telefone, email, observacao, req.params.id]
    );
    const [rows] = await getPool().query('SELECT * FROM cliente WHERE id = ?', [req.params.id]);
    if (rows.length === 0) return res.status(404).json({ error: 'Cliente não encontrado.' });
    res.json(rows[0]);
  })
);

// DELETE /api/clientes/:id
router.delete(
  '/:id',
  asyncHandler(async (req, res) => {
    await getPool().query('DELETE FROM cliente WHERE id = ?', [req.params.id]);
    res.json({ ok: true });
  })
);

module.exports = router;
