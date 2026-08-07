const express = require('express');
const { getPool } = require('../db');
const { authRequired } = require('../middleware/auth');
const { asyncHandler, randomToken, agoraBr, publicBaseUrl } = require('../util');
const { recalcularTotal } = require('./ordens');

// ---------------------------------------------------------------------------
// Rotas AUTENTICADAS (oficina): gerar/enviar o link de aprovação ao cliente.
// ---------------------------------------------------------------------------
const authRouter = express.Router();
authRouter.use(authRequired);

// POST /api/ordens/:id/aprovacao/enviar  -> gera token e coloca a OS em PENDENTE
authRouter.post(
  '/:id/aprovacao/enviar',
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const [rows] = await pool.query('SELECT * FROM ordem_servico WHERE id = ?', [req.params.id]);
    if (rows.length === 0) return res.status(404).json({ error: 'OS não encontrada.' });
    const os = rows[0];

    const token = os.aprovacao_token || randomToken(24);
    await pool.query(
      `UPDATE ordem_servico
          SET aprovacao_token = ?, aprovacao_status = 'PENDENTE', status = 'AGUARDANDO_APROVACAO',
              aprovacao_data = NULL, aprovacao_obs = NULL
        WHERE id = ?`,
      [token, req.params.id]
    );

    const link = `${publicBaseUrl(req)}/aprovar.html?token=${token}`;

    // Monta uma mensagem pronta para WhatsApp com os dados do cliente.
    const [[info]] = await pool.query(
      `SELECT c.nome AS cliente_nome, c.telefone, v.modelo, v.placa, os.valor_total
         FROM ordem_servico os
         JOIN cliente c ON c.id = os.cliente_id
         JOIN veiculo v ON v.id = os.veiculo_id
        WHERE os.id = ?`,
      [req.params.id]
    );
    const mensagem =
      `Olá ${info.cliente_nome}! Segue o orçamento do seu ${info.modelo} (${info.placa}).\n` +
      `Total: R$ ${Number(info.valor_total).toFixed(2).replace('.', ',')}.\n` +
      `Para APROVAR ou RECUSAR, acesse: ${link}`;

    res.json({ token, link, mensagem, telefone: info.telefone });
  })
);

// ---------------------------------------------------------------------------
// Rotas PÚBLICAS (cliente): consultar e responder pelo link, sem login.
// ---------------------------------------------------------------------------
const publicRouter = express.Router();

// GET /api/publico/aprovacao/:token  -> dados do orçamento para o cliente ver
publicRouter.get(
  '/:token',
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const [rows] = await pool.query(
      `SELECT os.id, os.data, os.status, os.descricao, os.valor_total,
              os.aprovacao_status, os.aprovacao_data, os.aprovacao_obs,
              c.nome AS cliente_nome,
              v.marca, v.modelo, v.placa, v.ano, v.cor
         FROM ordem_servico os
         JOIN cliente c ON c.id = os.cliente_id
         JOIN veiculo v ON v.id = os.veiculo_id
        WHERE os.aprovacao_token = ?`,
      [req.params.token]
    );
    if (rows.length === 0) {
      return res.status(404).json({ error: 'Orçamento não encontrado ou link inválido.' });
    }
    const os = rows[0];
    const [servicos] = await pool.query(
      'SELECT id, descricao, valor, aprovado FROM servico WHERE os_id = ? ORDER BY id',
      [os.id]
    );
    const [pecas] = await pool.query(
      'SELECT id, descricao, quantidade, valor, aprovado FROM peca WHERE os_id = ? ORDER BY id',
      [os.id]
    );
    res.json({ os, servicos, pecas });
  })
);

// POST /api/publico/aprovacao/:token
// { decisao: 'APROVAR'|'RECUSAR', observacao,
//   servicos_aprovados: [ids], pecas_aprovados: [ids] }
// Se as listas vierem, apenas os itens marcados são mantidos (os demais viram aprovado=0).
publicRouter.post(
  '/:token',
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const { decisao, observacao = '', servicos_aprovados, pecas_aprovados } = req.body || {};
    const dec = String(decisao || '').toUpperCase();
    if (dec !== 'APROVAR' && dec !== 'RECUSAR') {
      return res.status(400).json({ error: 'Decisão inválida.' });
    }
    const [rows] = await pool.query(
      'SELECT * FROM ordem_servico WHERE aprovacao_token = ?',
      [req.params.token]
    );
    if (rows.length === 0) {
      return res.status(404).json({ error: 'Orçamento não encontrado.' });
    }
    const os = rows[0];
    if (os.aprovacao_status === 'APROVADA' || os.aprovacao_status === 'REPROVADA') {
      return res.status(409).json({ error: 'Este orçamento já foi respondido.' });
    }

    const novoAprov = dec === 'APROVAR' ? 'APROVADA' : 'REPROVADA';
    const novoStatus = dec === 'APROVAR' ? 'APROVADA' : 'REPROVADA';

    if (dec === 'APROVAR') {
      // Aplica a seleção item a item, se enviada.
      const toIntSet = (arr) =>
        new Set((Array.isArray(arr) ? arr : []).map((n) => parseInt(n, 10)).filter((n) => !isNaN(n)));

      if (Array.isArray(servicos_aprovados)) {
        const keep = toIntSet(servicos_aprovados);
        const [servs] = await pool.query('SELECT id FROM servico WHERE os_id = ?', [os.id]);
        for (const s of servs) {
          await pool.query('UPDATE servico SET aprovado = ? WHERE id = ?', [keep.has(s.id) ? 1 : 0, s.id]);
        }
      }
      if (Array.isArray(pecas_aprovados)) {
        const keep = toIntSet(pecas_aprovados);
        const [pcs] = await pool.query('SELECT id FROM peca WHERE os_id = ?', [os.id]);
        for (const p of pcs) {
          await pool.query('UPDATE peca SET aprovado = ? WHERE id = ?', [keep.has(p.id) ? 1 : 0, p.id]);
        }
      }
      // Recalcula o total com base apenas nos itens aprovados.
      await recalcularTotal(os.id);
    }

    await pool.query(
      `UPDATE ordem_servico
          SET aprovacao_status = ?, status = ?, aprovacao_data = ?, aprovacao_obs = ?
        WHERE aprovacao_token = ?`,
      [novoAprov, novoStatus, agoraBr(), observacao, req.params.token]
    );

    const [[novo]] = await pool.query('SELECT valor_total FROM ordem_servico WHERE id = ?', [os.id]);
    res.json({ ok: true, aprovacao_status: novoAprov, valor_total: novo.valor_total });
  })
);

module.exports = { authRouter, publicRouter };
