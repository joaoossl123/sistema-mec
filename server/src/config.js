require('dotenv').config();

// Suporte a MySQL gerenciado via string de conexão (Railway/Render/etc.).
// Aceita DATABASE_URL ou MYSQL_URL no formato mysql://user:pass@host:port/db
let dbFromUrl = {};
const dbUrl = process.env.DATABASE_URL || process.env.MYSQL_URL || process.env.MYSQL_PUBLIC_URL || '';
if (dbUrl) {
  try {
    const u = new URL(dbUrl);
    dbFromUrl = {
      host: u.hostname,
      port: u.port,
      user: decodeURIComponent(u.username),
      password: decodeURIComponent(u.password),
      database: u.pathname.replace(/^\//, ''),
    };
  } catch (e) {
    console.warn('[config] DATABASE_URL/MYSQL_URL inválida, usando variáveis DB_*.');
  }
}

const config = {
  port: parseInt(process.env.PORT || '3000', 10),
  db: {
    // Prioridade: DB_* -> variáveis do Railway (MYSQL*) -> string de conexão -> padrão local.
    host: process.env.DB_HOST || process.env.MYSQLHOST || dbFromUrl.host || 'localhost',
    port: parseInt(process.env.DB_PORT || process.env.MYSQLPORT || dbFromUrl.port || '3306', 10),
    user: process.env.DB_USER || process.env.MYSQLUSER || dbFromUrl.user || 'root',
    password: process.env.DB_PASSWORD || process.env.MYSQLPASSWORD || dbFromUrl.password || '',
    database: process.env.DB_NAME || process.env.MYSQLDATABASE || dbFromUrl.database || 'sistema_mec',
  },
  jwt: {
    secret: process.env.JWT_SECRET || 'sistema-mec-dev-secret-change-me',
    expiresIn: process.env.JWT_EXPIRES || '30d',
  },
  admin: {
    nome: process.env.ADMIN_NOME || 'Administrador',
    email: process.env.ADMIN_EMAIL || 'admin@oficina.com',
    senha: process.env.ADMIN_SENHA || '123456',
  },
  // Login com Google (opcional). Só é ativado quando GOOGLE_CLIENT_ID é definido
  // e a aplicação é servida via HTTPS/localhost (exigência do Google).
  googleClientId: process.env.GOOGLE_CLIENT_ID || '',
  publicBaseUrl: process.env.PUBLIC_BASE_URL || `http://localhost:${process.env.PORT || 3000}`,
};

module.exports = config;
