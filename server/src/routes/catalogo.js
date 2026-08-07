const express = require('express');
const { getPool, proximoCodigo } = require('../db');
const { authRequired } = require('../middleware/auth');
const { asyncHandler } = require('../util');

const router = express.Router();
router.use(authRequired);

// ------------------------------- Produtos -------------------------------
router.get(
  '/produtos',
  asyncHandler(async (req, res) => {
    const [rows] = await getPool().query('SELECT * FROM produto ORDER BY nome ASC');
    res.json(rows);
  })
);

router.post(
  '/produtos',
  asyncHandler(async (req, res) => {
    const { nome, valor = 0, unidade = 'un' } = req.body || {};
    if (!nome || !String(nome).trim()) {
      return res.status(400).json({ error: 'Informe o nome do produto.' });
    }
    const codigo = await proximoCodigo('produto');
    const [r] = await getPool().query(
      'INSERT INTO produto (codigo, nome, valor, unidade) VALUES (?, ?, ?, ?)',
      [codigo, nome.trim(), Number(valor) || 0, String(unidade || 'un').trim() || 'un']
    );
    const [[row]] = await getPool().query('SELECT * FROM produto WHERE id = ?', [r.insertId]);
    res.status(201).json(row);
  })
);

router.put(
  '/produtos/:id',
  asyncHandler(async (req, res) => {
    const { nome, valor = 0, unidade = 'un' } = req.body || {};
    if (!nome || !String(nome).trim()) {
      return res.status(400).json({ error: 'Informe o nome do produto.' });
    }
    await getPool().query(
      'UPDATE produto SET nome = ?, valor = ?, unidade = ? WHERE id = ?',
      [nome.trim(), Number(valor) || 0, String(unidade || 'un').trim() || 'un', req.params.id]
    );
    const [[row]] = await getPool().query('SELECT * FROM produto WHERE id = ?', [req.params.id]);
    if (!row) return res.status(404).json({ error: 'Produto não encontrado.' });
    res.json(row);
  })
);

router.delete(
  '/produtos/:id',
  asyncHandler(async (req, res) => {
    await getPool().query('DELETE FROM produto WHERE id = ?', [req.params.id]);
    res.json({ ok: true });
  })
);

// ------------------------------- Serviços -------------------------------
router.get(
  '/servicos',
  asyncHandler(async (req, res) => {
    const [rows] = await getPool().query('SELECT * FROM servico_catalogo ORDER BY nome ASC');
    res.json(rows);
  })
);

router.post(
  '/servicos',
  asyncHandler(async (req, res) => {
    const { nome, valor = 0 } = req.body || {};
    if (!nome || !String(nome).trim()) {
      return res.status(400).json({ error: 'Informe o nome do serviço.' });
    }
    const codigo = await proximoCodigo('servico_catalogo');
    const [r] = await getPool().query(
      'INSERT INTO servico_catalogo (codigo, nome, valor) VALUES (?, ?, ?)',
      [codigo, nome.trim(), Number(valor) || 0]
    );
    const [[row]] = await getPool().query('SELECT * FROM servico_catalogo WHERE id = ?', [r.insertId]);
    res.status(201).json(row);
  })
);

router.put(
  '/servicos/:id',
  asyncHandler(async (req, res) => {
    const { nome, valor = 0 } = req.body || {};
    if (!nome || !String(nome).trim()) {
      return res.status(400).json({ error: 'Informe o nome do serviço.' });
    }
    await getPool().query(
      'UPDATE servico_catalogo SET nome = ?, valor = ? WHERE id = ?',
      [nome.trim(), Number(valor) || 0, req.params.id]
    );
    const [[row]] = await getPool().query('SELECT * FROM servico_catalogo WHERE id = ?', [req.params.id]);
    if (!row) return res.status(404).json({ error: 'Serviço não encontrado.' });
    res.json(row);
  })
);

router.delete(
  '/servicos/:id',
  asyncHandler(async (req, res) => {
    await getPool().query('DELETE FROM servico_catalogo WHERE id = ?', [req.params.id]);
    res.json({ ok: true });
  })
);

module.exports = { router };
