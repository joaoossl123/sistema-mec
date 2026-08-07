const fs = require('node:fs');
const path = require('node:path');
const express = require('express');
const multer = require('multer');
const { getPool } = require('../db');
const { authRequired } = require('../middleware/auth');
const { asyncHandler, randomToken, agoraBr, publicBaseUrl } = require('../util');
const { ITENS_PADRAO } = require('./vistorias');

// Pasta onde as fotos do checklist são gravadas.
const UPLOAD_DIR = path.join(__dirname, '..', '..', 'uploads', 'checklist');
fs.mkdirSync(UPLOAD_DIR, { recursive: true });

const storage = multer.diskStorage({
  destination: (req, file, cb) => cb(null, UPLOAD_DIR),
  filename: (req, file, cb) => {
    const ext = (path.extname(file.originalname || '') || '.jpg').toLowerCase().slice(0, 6);
    cb(null, `${Date.now()}-${randomToken(6)}${ext}`);
  },
});
const upload = multer({
  storage,
  limits: { fileSize: 15 * 1024 * 1024 }, // 15 MB por foto
  fileFilter: (req, file, cb) => cb(null, /^image\//.test(file.mimetype)),
});

async function montarChecklistPorToken(token) {
  const pool = getPool();
  const [rows] = await pool.query(
    `SELECT vi.*, os.descricao AS os_descricao, os.data AS os_data,
            c.nome AS cliente_nome, v.marca, v.modelo, v.placa, v.ano, v.cor
       FROM vistoria vi
       JOIN ordem_servico os ON os.id = vi.os_id
       JOIN cliente c ON c.id = os.cliente_id
       JOIN veiculo v ON v.id = vi.veiculo_id
      WHERE vi.token = ?`,
    [token]
  );
  if (rows.length === 0) return null;
  const v = rows[0];
  const [itens] = await pool.query(
    'SELECT id, item, estado, observacao FROM vistoria_item WHERE vistoria_id = ? ORDER BY id',
    [v.id]
  );
  const [fotos] = await pool.query(
    'SELECT id, arquivo, legenda, criado_em FROM vistoria_foto WHERE vistoria_id = ? ORDER BY id',
    [v.id]
  );
  v.itens = itens;
  v.fotos = fotos.map((f) => ({ ...f, url: `/uploads/checklist/${f.arquivo}` }));
  return v;
}

// ---------------------------------------------------------------------------
// Rotas AUTENTICADAS (oficina): gerar o link do checklist para o mecânico.
// Montadas sob /api/ordens.
// ---------------------------------------------------------------------------
const authRouter = express.Router();
authRouter.use(authRequired);

// POST /api/ordens/:id/checklist/gerar  { tipo: 'ENTRADA'|'SAIDA' }
authRouter.post(
  '/:id/checklist/gerar',
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const tipo = String(req.body?.tipo || 'ENTRADA').toUpperCase() === 'SAIDA' ? 'SAIDA' : 'ENTRADA';

    const [rows] = await pool.query('SELECT * FROM ordem_servico WHERE id = ?', [req.params.id]);
    if (rows.length === 0) return res.status(404).json({ error: 'OS não encontrada.' });
    const os = rows[0];

    // Reaproveita um checklist PENDENTE do mesmo tipo (se já houver), senão cria um novo.
    let vistoriaId;
    let token;
    const [existentes] = await pool.query(
      "SELECT id, token FROM vistoria WHERE os_id = ? AND tipo = ? AND status = 'PENDENTE' AND token IS NOT NULL ORDER BY id DESC LIMIT 1",
      [os.id, tipo]
    );
    if (existentes.length > 0) {
      vistoriaId = existentes[0].id;
      token = existentes[0].token;
    } else {
      token = randomToken(24);
      const [r] = await pool.query(
        `INSERT INTO vistoria (os_id, veiculo_id, tipo, data, token, status)
         VALUES (?, ?, ?, ?, ?, 'PENDENTE')`,
        [os.id, os.veiculo_id, tipo, agoraBr(), token]
      );
      vistoriaId = r.insertId;
      for (const item of ITENS_PADRAO) {
        await pool.query(
          "INSERT INTO vistoria_item (vistoria_id, item, estado, observacao) VALUES (?, ?, 'OK', '')",
          [vistoriaId, item]
        );
      }
    }

    const link = `${publicBaseUrl(req)}/checklist.html?token=${token}`;
    const [[info]] = await pool.query(
      `SELECT v.marca, v.modelo, v.placa FROM ordem_servico os
         JOIN veiculo v ON v.id = os.veiculo_id WHERE os.id = ?`,
      [os.id]
    );
    const mensagem =
      `Checklist de ${tipo === 'SAIDA' ? 'saída' : 'entrada'} — ${info.marca} ${info.modelo} (${info.placa}).\n` +
      `Abra o link para preencher o checklist e anexar as fotos:\n${link}`;

    res.status(201).json({ token, link, mensagem, vistoria_id: vistoriaId, tipo });
  })
);

// ---------------------------------------------------------------------------
// Rotas PÚBLICAS (mecânico): abrir/preencher o checklist e enviar fotos.
// Montadas sob /api/publico/checklist. Sem login (autoriza pelo token).
// ---------------------------------------------------------------------------
const publicRouter = express.Router();

// GET /api/publico/checklist/:token
publicRouter.get(
  '/:token',
  asyncHandler(async (req, res) => {
    const v = await montarChecklistPorToken(req.params.token);
    if (!v) return res.status(404).json({ error: 'Checklist não encontrado ou link inválido.' });
    res.json(v);
  })
);

// POST /api/publico/checklist/:token  -> salva cabeçalho + itens (e conclui)
// { quilometragem, nivel_combustivel, responsavel, observacoes, finalizar,
//   itens: [{ item, estado, observacao }] }
publicRouter.post(
  '/:token',
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const [rows] = await pool.query('SELECT * FROM vistoria WHERE token = ?', [req.params.token]);
    if (rows.length === 0) return res.status(404).json({ error: 'Checklist não encontrado.' });
    const v = rows[0];

    const {
      quilometragem = v.quilometragem,
      nivel_combustivel = v.nivel_combustivel,
      responsavel = v.responsavel,
      observacoes = v.observacoes,
      itens,
      finalizar = true,
    } = req.body || {};

    const novoStatus = finalizar ? 'CONCLUIDA' : 'PENDENTE';
    await pool.query(
      `UPDATE vistoria SET quilometragem = ?, nivel_combustivel = ?, responsavel = ?,
              observacoes = ?, status = ?, data = ? WHERE id = ?`,
      [quilometragem, nivel_combustivel, responsavel, observacoes, novoStatus, agoraBr(), v.id]
    );

    if (Array.isArray(itens)) {
      await pool.query('DELETE FROM vistoria_item WHERE vistoria_id = ?', [v.id]);
      for (const it of itens) {
        await pool.query(
          'INSERT INTO vistoria_item (vistoria_id, item, estado, observacao) VALUES (?, ?, ?, ?)',
          [v.id, it.item || '', String(it.estado || 'OK').toUpperCase(), it.observacao || '']
        );
      }
    }

    res.json(await montarChecklistPorToken(req.params.token));
  })
);

// POST /api/publico/checklist/:token/foto  (multipart, campo "foto")
publicRouter.post(
  '/:token/foto',
  upload.single('foto'),
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const [rows] = await pool.query('SELECT id FROM vistoria WHERE token = ?', [req.params.token]);
    if (rows.length === 0) {
      if (req.file) fs.unlink(path.join(UPLOAD_DIR, req.file.filename), () => {});
      return res.status(404).json({ error: 'Checklist não encontrado.' });
    }
    if (!req.file) return res.status(400).json({ error: 'Envie uma imagem no campo "foto".' });

    const legenda = String(req.body?.legenda || '').slice(0, 200);
    const [r] = await pool.query(
      'INSERT INTO vistoria_foto (vistoria_id, arquivo, legenda, criado_em) VALUES (?, ?, ?, ?)',
      [rows[0].id, req.file.filename, legenda, agoraBr()]
    );
    res.status(201).json({
      id: r.insertId,
      arquivo: req.file.filename,
      legenda,
      url: `/uploads/checklist/${req.file.filename}`,
    });
  })
);

// DELETE /api/publico/checklist/:token/foto/:fotoId
publicRouter.delete(
  '/:token/foto/:fotoId',
  asyncHandler(async (req, res) => {
    const pool = getPool();
    const [rows] = await pool.query(
      `SELECT vf.id, vf.arquivo FROM vistoria_foto vf
         JOIN vistoria vi ON vi.id = vf.vistoria_id
        WHERE vi.token = ? AND vf.id = ?`,
      [req.params.token, req.params.fotoId]
    );
    if (rows.length === 0) return res.status(404).json({ error: 'Foto não encontrada.' });
    await pool.query('DELETE FROM vistoria_foto WHERE id = ?', [rows[0].id]);
    fs.unlink(path.join(UPLOAD_DIR, rows[0].arquivo), () => {});
    res.json({ ok: true });
  })
);

module.exports = { authRouter, publicRouter };
