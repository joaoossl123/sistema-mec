const fs = require('fs');
const path = require('path');
const mysql = require('mysql2/promise');
const bcrypt = require('bcryptjs');
const config = require('./config');

let pool = null;

/**
 * Cria o banco (se não existir), o pool de conexões, aplica o schema.sql
 * e garante o usuário administrador. Deixa tudo pronto para "rodar certinho".
 */
async function initDatabase() {
  // 1) Conecta sem selecionar banco para poder criá-lo.
  const bootstrap = await mysql.createConnection({
    host: config.db.host,
    port: config.db.port,
    user: config.db.user,
    password: config.db.password,
    multipleStatements: true,
  });

  // Em bancos gerenciados (ex.: Railway) o database já existe e o usuário pode
  // não ter permissão de CREATE DATABASE — nesse caso apenas seguimos em frente.
  try {
    await bootstrap.query(
      `CREATE DATABASE IF NOT EXISTS \`${config.db.database}\` ` +
        `CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci`
    );
  } catch (e) {
    console.warn(`[db] Não foi possível criar o banco (provavelmente já existe): ${e.code || e.message}`);
  }
  await bootstrap.end();

  // 2) Cria o pool já no banco correto.
  pool = mysql.createPool({
    host: config.db.host,
    port: config.db.port,
    user: config.db.user,
    password: config.db.password,
    database: config.db.database,
    waitForConnections: true,
    connectionLimit: 10,
    queueLimit: 0,
    multipleStatements: true,
    decimalNumbers: true,
    dateStrings: true,
  });

  // 3) Aplica o schema (CREATE TABLE IF NOT EXISTS ...).
  const schema = fs.readFileSync(path.join(__dirname, 'schema.sql'), 'utf8');
  await pool.query(schema);

  // 3.1) Ajustes idempotentes para bancos já criados em versões anteriores.
  await ensureSchemaUpgrades();

  // 4) Garante o usuário admin padrão.
  await ensureAdminUser();

  console.log(`[db] Banco "${config.db.database}" pronto em ${config.db.host}:${config.db.port}`);
  return pool;
}

/**
 * Ajusta colunas que possam ter sido criadas com o tipo antigo.
 * A data de aprovação é gravada no formato brasileiro (dd/MM/yyyy HH:mm),
 * então precisa ser VARCHAR (não TIMESTAMP).
 */
async function ensureSchemaUpgrades() {
  const tentar = async (sql) => {
    try { await pool.query(sql); } catch (e) { /* já aplicado / ignora */ }
  };
  await tentar("ALTER TABLE ordem_servico MODIFY COLUMN aprovacao_data VARCHAR(30) NULL");
  // Aprovação item a item: coluna 'aprovado' em serviço e peça.
  await tentar("ALTER TABLE servico ADD COLUMN aprovado TINYINT(1) NOT NULL DEFAULT 1");
  await tentar("ALTER TABLE peca ADD COLUMN aprovado TINYINT(1) NOT NULL DEFAULT 1");
  // Checklist por link do mecânico: token/status na vistoria (tabela vistoria_foto criada pelo schema).
  await tentar("ALTER TABLE vistoria ADD COLUMN token VARCHAR(64) NULL");
  await tentar("ALTER TABLE vistoria ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PENDENTE'");
  await tentar("ALTER TABLE vistoria ADD UNIQUE KEY uk_vistoria_token (token)");

  // Sincronização offline: coluna 'codigo' global única em cliente/veiculo/OS.
  await tentar('ALTER TABLE cliente ADD COLUMN codigo BIGINT NULL');
  await tentar('ALTER TABLE cliente ADD UNIQUE KEY uk_cliente_codigo (codigo)');
  await tentar('ALTER TABLE veiculo ADD COLUMN codigo BIGINT NULL');
  await tentar('ALTER TABLE veiculo ADD UNIQUE KEY uk_veiculo_codigo (codigo)');
  await tentar('ALTER TABLE ordem_servico ADD COLUMN codigo BIGINT NULL');
  await tentar('ALTER TABLE ordem_servico ADD UNIQUE KEY uk_os_codigo (codigo)');
  // Backfill: registros antigos recebem codigo = id (já é único).
  await tentar('UPDATE cliente SET codigo = id WHERE codigo IS NULL');
  await tentar('UPDATE veiculo SET codigo = id WHERE codigo IS NULL');
  await tentar('UPDATE ordem_servico SET codigo = id WHERE codigo IS NULL');
  // Garante que a sequência comece acima de qualquer código já existente.
  await inicializarSequencia('cliente');
  await inicializarSequencia('veiculo');
  await inicializarSequencia('ordem_servico');
}

/**
 * Ajusta a sequência de uma entidade para nunca ficar abaixo de MAX(codigo)+1.
 * É idempotente (usa GREATEST), então roda com segurança a cada inicialização.
 */
async function inicializarSequencia(entidade) {
  const permitidas = { cliente: 'cliente', veiculo: 'veiculo', ordem_servico: 'ordem_servico' };
  const tabela = permitidas[entidade];
  if (!tabela) return;
  const [[m]] = await pool.query(`SELECT COALESCE(MAX(codigo), 0) AS mx FROM ${tabela}`);
  const inicio = Number(m.mx) + 1;
  await pool.query(
    'INSERT INTO sequencia (entidade, proximo) VALUES (?, ?) ON DUPLICATE KEY UPDATE proximo = GREATEST(proximo, ?)',
    [entidade, inicio, inicio]
  );
}

/**
 * Reserva um bloco de códigos para uma entidade de forma atômica (transação
 * com bloqueio de linha). Retorna { inicio, fim } — o dispositivo pode usar
 * esse intervalo offline sem colidir com outros aparelhos.
 */
async function reservarCodigos(entidade, quantidade = 1) {
  const qtd = Math.max(1, Number.parseInt(quantidade, 10) || 1);
  const conn = await pool.getConnection();
  try {
    await conn.beginTransaction();
    await conn.query(
      'INSERT INTO sequencia (entidade, proximo) VALUES (?, 1) ON DUPLICATE KEY UPDATE entidade = entidade',
      [entidade]
    );
    const [[row]] = await conn.query('SELECT proximo FROM sequencia WHERE entidade = ? FOR UPDATE', [entidade]);
    const inicio = Number(row.proximo);
    await conn.query('UPDATE sequencia SET proximo = ? WHERE entidade = ?', [inicio + qtd, entidade]);
    await conn.commit();
    return { inicio, fim: inicio + qtd - 1, quantidade: qtd };
  } catch (e) {
    await conn.rollback();
    throw e;
  } finally {
    conn.release();
  }
}

/** Retorna o próximo código único de uma entidade (reserva de 1). */
async function proximoCodigo(entidade) {
  const { inicio } = await reservarCodigos(entidade, 1);
  return inicio;
}

async function ensureAdminUser() {
  const [rows] = await pool.query('SELECT id FROM usuario WHERE email = ? LIMIT 1', [
    config.admin.email,
  ]);
  if (rows.length === 0) {
    const hash = await bcrypt.hash(config.admin.senha, 10);
    await pool.query('INSERT INTO usuario (nome, email, senha_hash) VALUES (?, ?, ?)', [
      config.admin.nome,
      config.admin.email,
      hash,
    ]);
    console.log(`[db] Usuário admin criado: ${config.admin.email} (senha em .env)`);
  }
}

function getPool() {
  if (!pool) throw new Error('Pool não inicializado. Chame initDatabase() primeiro.');
  return pool;
}

module.exports = { initDatabase, getPool, reservarCodigos, proximoCodigo };
