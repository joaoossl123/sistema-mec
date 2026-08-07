const jwt = require('jsonwebtoken');
const config = require('../config');

/**
 * Middleware que exige um token JWT válido no header Authorization: Bearer <token>.
 * Injeta req.user = { id, nome, email }.
 */
function authRequired(req, res, next) {
  const header = req.headers.authorization || '';
  const token = header.startsWith('Bearer ') ? header.slice(7) : null;
  if (!token) {
    return res.status(401).json({ error: 'Token ausente. Faça login.' });
  }
  try {
    const payload = jwt.verify(token, config.jwt.secret);
    req.user = { id: payload.sub, nome: payload.nome, email: payload.email };
    next();
  } catch (e) {
    return res.status(401).json({ error: 'Sessão inválida ou expirada.' });
  }
}

function signToken(user) {
  return jwt.sign(
    { sub: user.id, nome: user.nome, email: user.email },
    config.jwt.secret,
    { expiresIn: config.jwt.expiresIn }
  );
}

module.exports = { authRequired, signToken };
