const express = require('express');
const { getPool } = require('../db');
const { authRequired } = require('../middleware/auth');
const { asyncHandler } = require('../util');

const router = express.Router();
router.use(authRequired);

const ABERTA = "UPPER(TRIM(status)) <> 'FINALIZADA'";
const FECHADA = "UPPER(TRIM(status)) = 'FINALIZADA'";

// GET /api/gestao/dashboard
router.get(
  '/dashboard',
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const num = (v) => Number(v || 0);

    const [[abertas]] = await pool.query(
      `SELECT COUNT(*) q, COALESCE(SUM(valor_total),0) v FROM ordem_servico WHERE ${ABERTA}`
    );
    const [[fechadas]] = await pool.query(
      `SELECT COUNT(*) q, COALESCE(SUM(valor_total),0) v FROM ordem_servico WHERE ${FECHADA}`
    );
    const [[aReceber]] = await pool.query(
      `SELECT COALESCE(SUM(valor_total),0) v FROM ordem_servico WHERE ${FECHADA} AND pago = 0`
    );
    const [[recebido]] = await pool.query(
      `SELECT COALESCE(SUM(valor_total),0) v FROM ordem_servico WHERE ${FECHADA} AND pago = 1`
    );
    const [[pecas]] = await pool.query(
      'SELECT COALESCE(SUM(quantidade*valor),0) v FROM peca'
    );
    const [[servicos]] = await pool.query('SELECT COALESCE(SUM(valor),0) v FROM servico');
    const [[clientes]] = await pool.query('SELECT COUNT(*) q FROM cliente');
    const [[veiculos]] = await pool.query('SELECT COUNT(*) q FROM veiculo');
    const [[aguardando]] = await pool.query(
      "SELECT COUNT(*) q FROM ordem_servico WHERE aprovacao_status = 'PENDENTE'"
    );
    const [[vistorias]] = await pool.query('SELECT COUNT(*) q FROM vistoria');

    res.json({
      osAbertas: { qtd: num(abertas.q), valor: num(abertas.v) },
      osFechadas: { qtd: num(fechadas.q), valor: num(fechadas.v) },
      aReceber: num(aReceber.v),
      recebido: num(recebido.v),
      pecasTotal: num(pecas.v),
      servicosTotal: num(servicos.v),
      totalClientes: num(clientes.q),
      totalVeiculos: num(veiculos.q),
      aguardandoAprovacao: num(aguardando.q),
      totalVistorias: num(vistorias.q),
    });
  })
);

module.exports = router;
