const express = require('express');
const { getPool } = require('../db');
const { authRequired } = require('../middleware/auth');
const { asyncHandler, agoraBr } = require('../util');

const router = express.Router();
router.use(authRequired);

/**
 * Itens padrão do checklist de vistoria. O app/web podem enviar sua própria
 * lista, mas se não enviarem, usamos estes como base.
 */
const ITENS_PADRAO = [
  'Lataria / Pintura',
  'Para-brisa / Vidros',
  'Faróis / Lanternas',
  'Retrovisores',
  'Pneus / Estepe',
  'Rodas / Calotas',
  'Bancos / Estofados',
  'Painel / Instrumentos',
  'Ar-condicionado',
  'Rádio / Multimídia',
  'Chave / Controle',
  'Documentos',
  'Ferramentas / Macaco',
  'Nível de óleo',
  'Nível de água',
  'Freios',
  'Bateria',
  'Limpadores',
];

router.get('/itens-padrao', (req, res) => res.json(ITENS_PADRAO));

async function montarVistoria(vistoriaId) {
  const pool = getPool();
  const [rows] = await pool.query('SELECT * FROM vistoria WHERE id = ?', [vistoriaId]);
  if (rows.length === 0) return null;
  const v = rows[0];
  const [itens] = await pool.query('SELECT * FROM vistoria_item WHERE vistoria_id = ? ORDER BY id', [
    vistoriaId,
  ]);
  const [fotos] = await pool.query(
    'SELECT id, arquivo, legenda, criado_em FROM vistoria_foto WHERE vistoria_id = ? ORDER BY id',
    [vistoriaId]
  );
  v.itens = itens;
  v.fotos = fotos.map((f) => ({ ...f, url: `/uploads/checklist/${f.arquivo}` }));
  return v;
}

// GET /api/vistorias?osId=1
router.get(
  '/',
  asyncHandler(async (req, res) => {
    const { osId } = req.query;
    let sql =
      'SELECT vi.*, v.placa, v.modelo, v.marca FROM vistoria vi JOIN veiculo v ON v.id = vi.veiculo_id';
    const params = [];
    if (osId) {
      sql += ' WHERE vi.os_id = ?';
      params.push(osId);
    }
    sql += ' ORDER BY vi.id DESC';
    const [rows] = await getPool().query(sql, params);
    res.json(rows);
  })
);

// GET /api/vistorias/:id  (com itens)
router.get(
  '/:id',
  asyncHandler(async (req, res) => {
    const v = await montarVistoria(req.params.id);
    if (!v) return res.status(404).json({ error: 'Vistoria não encontrada.' });
    res.json(v);
  })
);

// POST /api/vistorias
// { os_id, veiculo_id, tipo, quilometragem, nivel_combustivel, observacoes, responsavel,
//   itens: [{ item, estado, observacao }] }
router.post(
  '/',
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const {
      os_id,
      veiculo_id,
      tipo = 'ENTRADA',
      data = agoraBr(),
      quilometragem = '',
      nivel_combustivel = '',
      observacoes = '',
      responsavel = '',
      itens,
    } = req.body || {};

    if (!os_id || !veiculo_id) {
      return res.status(400).json({ error: 'Informe a OS e o veículo da vistoria.' });
    }
    const tipoNorm = String(tipo).toUpperCase() === 'SAIDA' ? 'SAIDA' : 'ENTRADA';

    const [r] = await pool.query(
      `INSERT INTO vistoria (os_id, veiculo_id, tipo, data, quilometragem, nivel_combustivel, observacoes, responsavel)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
      [os_id, veiculo_id, tipoNorm, data, quilometragem, nivel_combustivel, observacoes, responsavel]
    );
    const vistoriaId = r.insertId;

    const lista = Array.isArray(itens) && itens.length > 0
      ? itens
      : ITENS_PADRAO.map((item) => ({ item, estado: 'OK', observacao: '' }));

    for (const it of lista) {
      await pool.query(
        'INSERT INTO vistoria_item (vistoria_id, item, estado, observacao) VALUES (?, ?, ?, ?)',
        [vistoriaId, it.item || '', (it.estado || 'OK').toUpperCase(), it.observacao || '']
      );
    }
    res.status(201).json(await montarVistoria(vistoriaId));
  })
);

// PUT /api/vistorias/:id  (atualiza cabeçalho + substitui itens)
router.put(
  '/:id',
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const [rows] = await pool.query('SELECT * FROM vistoria WHERE id = ?', [req.params.id]);
    if (rows.length === 0) return res.status(404).json({ error: 'Vistoria não encontrada.' });
    const cur = rows[0];
    const {
      tipo = cur.tipo,
      quilometragem = cur.quilometragem,
      nivel_combustivel = cur.nivel_combustivel,
      observacoes = cur.observacoes,
      responsavel = cur.responsavel,
      itens,
    } = req.body || {};

    await pool.query(
      'UPDATE vistoria SET tipo = ?, quilometragem = ?, nivel_combustivel = ?, observacoes = ?, responsavel = ? WHERE id = ?',
      [tipo, quilometragem, nivel_combustivel, observacoes, responsavel, req.params.id]
    );
    if (Array.isArray(itens)) {
      await pool.query('DELETE FROM vistoria_item WHERE vistoria_id = ?', [req.params.id]);
      for (const it of itens) {
        await pool.query(
          'INSERT INTO vistoria_item (vistoria_id, item, estado, observacao) VALUES (?, ?, ?, ?)',
          [req.params.id, it.item || '', (it.estado || 'OK').toUpperCase(), it.observacao || '']
        );
      }
    }
    res.json(await montarVistoria(req.params.id));
  })
);

// DELETE /api/vistorias/:id
router.delete(
  '/:id',
  asyncHandler(async (req, res) => {
    await getPool().query('DELETE FROM vistoria WHERE id = ?', [req.params.id]);
    res.json({ ok: true });
  })
);

module.exports = { router, ITENS_PADRAO };
