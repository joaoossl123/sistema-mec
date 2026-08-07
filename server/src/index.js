const path = require('path');
const express = require('express');
const cors = require('cors');
const config = require('./config');
const { initDatabase } = require('./db');

const authRoutes = require('./routes/auth');
const clientesRoutes = require('./routes/clientes');
const veiculosRoutes = require('./routes/veiculos');
const { router: ordensRoutes } = require('./routes/ordens');
const { router: vistoriasRoutes } = require('./routes/vistorias');
const { authRouter: aprovAuthRoutes, publicRouter: aprovPublicRoutes } = require('./routes/aprovacao');
const { authRouter: checklistAuthRoutes, publicRouter: checklistPublicRoutes } = require('./routes/checklist');
const gestaoRoutes = require('./routes/gestao');
const { router: placaRoutes } = require('./routes/placa');
const { router: syncRoutes } = require('./routes/sync');
const { router: catalogoRoutes } = require('./routes/catalogo');

async function main() {
  await initDatabase();

  const app = express();
  app.use(cors());
  app.use(express.json({ limit: '5mb' }));

  // Healthcheck simples (útil para o app e para diagnosticar rede).
  app.get('/api/health', (req, res) => res.json({ ok: true, service: 'sistema-mec', ts: Date.now() }));

  // API autenticada
  app.use('/api/auth', authRoutes);
  app.use('/api/clientes', clientesRoutes);
  app.use('/api/veiculos', veiculosRoutes);
  app.use('/api/ordens', ordensRoutes);
  app.use('/api/ordens', aprovAuthRoutes); // /api/ordens/:id/aprovacao/enviar
  app.use('/api/ordens', checklistAuthRoutes); // /api/ordens/:id/checklist/gerar
  app.use('/api/vistorias', vistoriasRoutes);
  app.use('/api/gestao', gestaoRoutes);
  app.use('/api/placa', placaRoutes);
  app.use('/api/sync', syncRoutes);
  app.use('/api/catalogo', catalogoRoutes);

  // API pública (sem login, autorizada por token no link)
  app.use('/api/publico/aprovacao', aprovPublicRoutes);
  app.use('/api/publico/checklist', checklistPublicRoutes);

  // App Web (frontend estático)
  const publicDir = path.join(__dirname, '..', 'public');
  app.use(express.static(publicDir));

  // Fotos do checklist enviadas pelos mecânicos.
  app.use('/uploads', express.static(path.join(__dirname, '..', 'uploads')));

  // Middleware de erro central
  app.use((err, req, res, next) => {
    console.error('[erro]', err.message);
    res.status(err.status || 500).json({ error: err.message || 'Erro interno.' });
  });

  app.listen(config.port, '0.0.0.0', () => {
    console.log('==================================================');
    console.log(' Sistema Mec — servidor no ar');
    console.log(` Web/Local:  http://localhost:${config.port}`);
    console.log(` API:        http://localhost:${config.port}/api`);
    console.log(` Rede (LAN): http://SEU_IP:${config.port}  (para Android/Web)`);
    console.log('==================================================');
  });
}

main().catch((err) => {
  console.error('Falha ao iniciar o servidor:', err.message);
  console.error('Verifique se o MySQL está rodando e o .env está correto.');
  process.exit(1);
});
