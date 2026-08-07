const express = require('express');
const bcrypt = require('bcryptjs');
const { OAuth2Client } = require('google-auth-library');
const { getPool } = require('../db');
const { signToken, authRequired } = require('../middleware/auth');
const { asyncHandler, isValidEmail, randomToken } = require('../util');
const config = require('../config');

const router = express.Router();

const googleClient = config.googleClientId ? new OAuth2Client(config.googleClientId) : null;

// GET /api/auth/config  -> informa ao frontend se o login com Google está ativo
router.get('/config', (req, res) => {
  res.json({ googleClientId: config.googleClientId || '' });
});

// POST /api/auth/register  { nome, email, senha }
router.post(
  '/register',
  asyncHandler(async (req, res) => {
    const { nome, email, senha } = req.body || {};
    if (!nome || !email || !senha) {
      return res.status(400).json({ error: 'Informe nome, email e senha.' });
    }
    const emailNorm = String(email).trim().toLowerCase();
    if (!isValidEmail(emailNorm)) {
      return res.status(400).json({ error: 'Informe um e-mail válido (ex.: nome@dominio.com).' });
    }
    if (String(senha).length < 4) {
      return res.status(400).json({ error: 'A senha deve ter ao menos 4 caracteres.' });
    }
    const pool = getPool();
    const [exists] = await pool.query('SELECT id FROM usuario WHERE email = ? LIMIT 1', [emailNorm]);
    if (exists.length > 0) {
      return res.status(409).json({ error: 'Já existe uma conta com este e-mail.' });
    }
    const hash = await bcrypt.hash(String(senha), 10);
    const [result] = await pool.query(
      'INSERT INTO usuario (nome, email, senha_hash) VALUES (?, ?, ?)',
      [nome, emailNorm, hash]
    );
    const user = { id: result.insertId, nome, email: emailNorm };
    res.status(201).json({ token: signToken(user), user });
  })
);

// POST /api/auth/login  { email, senha }
router.post(
  '/login',
  asyncHandler(async (req, res) => {
    const { email, senha } = req.body || {};
    if (!email || !senha) {
      return res.status(400).json({ error: 'Informe e-mail e senha.' });
    }
    const emailNorm = String(email).trim().toLowerCase();
    const pool = getPool();
    const [rows] = await pool.query('SELECT * FROM usuario WHERE email = ? LIMIT 1', [emailNorm]);
    if (rows.length === 0) {
      return res.status(401).json({ error: 'E-mail ou senha inválidos.' });
    }
    const u = rows[0];
    const ok = await bcrypt.compare(String(senha), u.senha_hash);
    if (!ok) {
      return res.status(401).json({ error: 'E-mail ou senha inválidos.' });
    }
    const user = { id: u.id, nome: u.nome, email: u.email };
    res.json({ token: signToken(user), user });
  })
);

// POST /api/auth/google  { credential }  -> login/cadastro via Google (opcional)
router.post(
  '/google',
  asyncHandler(async (req, res) => {
    if (!googleClient) {
      return res.status(400).json({ error: 'Login com Google não está configurado neste servidor.' });
    }
    const { credential } = req.body || {};
    if (!credential) return res.status(400).json({ error: 'Token do Google ausente.' });

    let payload;
    try {
      const ticket = await googleClient.verifyIdToken({ idToken: credential, audience: config.googleClientId });
      payload = ticket.getPayload();
    } catch (e) {
      return res.status(401).json({ error: 'Não foi possível validar sua conta Google.' });
    }
    const email = String(payload.email || '').trim().toLowerCase();
    const nome = payload.name || email;
    if (!email || !payload.email_verified) {
      return res.status(401).json({ error: 'Conta Google sem e-mail verificado.' });
    }

    const pool = getPool();
    const [rows] = await pool.query('SELECT * FROM usuario WHERE email = ? LIMIT 1', [email]);
    let user;
    if (rows.length > 0) {
      user = { id: rows[0].id, nome: rows[0].nome, email: rows[0].email };
    } else {
      // Cria a conta na 1ª entrada com uma senha aleatória (login sempre via Google).
      const hash = await bcrypt.hash(randomToken(16), 10);
      const [result] = await pool.query('INSERT INTO usuario (nome, email, senha_hash) VALUES (?, ?, ?)', [nome, email, hash]);
      user = { id: result.insertId, nome, email };
    }
    res.json({ token: signToken(user), user });
  })
);

// GET /api/auth/me  (valida token)
router.get(
  '/me',
  authRequired,
  asyncHandler(async (req, res) => {
    res.json({ user: req.user });
  })
);

module.exports = router;
