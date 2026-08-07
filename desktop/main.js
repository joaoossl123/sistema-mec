const { app, BrowserWindow, shell, dialog } = require('electron');
const { spawn } = require('child_process');
const path = require('path');
const http = require('http');

const PORT = process.env.PORT || 3000;
const HEALTH_URL = `http://localhost:${PORT}/api/health`;
const APP_URL = `http://localhost:${PORT}`;

let serverProcess = null;
let mainWindow = null;

/** Verifica se o servidor já responde (evita subir duas vezes). */
function checkHealth() {
  return new Promise((resolve) => {
    const req = http.get(HEALTH_URL, (res) => {
      resolve(res.statusCode === 200);
      res.resume();
    });
    req.on('error', () => resolve(false));
    req.setTimeout(1000, () => { req.destroy(); resolve(false); });
  });
}

function waitForServer(timeoutMs = 30000) {
  const start = Date.now();
  return new Promise((resolve, reject) => {
    const tick = async () => {
      if (await checkHealth()) return resolve(true);
      if (Date.now() - start > timeoutMs) return reject(new Error('Servidor não respondeu a tempo.'));
      setTimeout(tick, 600);
    };
    tick();
  });
}

/** Caminho da pasta do servidor, tanto em dev quanto empacotado. */
function serverDir() {
  // Em produção (empacotado), o server vai em resources/server (ver electron-builder).
  const packaged = path.join(process.resourcesPath || '', 'server');
  const dev = path.join(__dirname, '..', 'server');
  return require('fs').existsSync(path.join(packaged, 'src', 'index.js')) ? packaged : dev;
}

async function startServer() {
  if (await checkHealth()) return; // já está rodando (ex.: iniciado à parte)
  const dir = serverDir();
  serverProcess = spawn(process.execPath, [path.join(dir, 'src', 'index.js')], {
    cwd: dir,
    env: { ...process.env, ELECTRON_RUN_AS_NODE: '1' },
    stdio: ['ignore', 'pipe', 'pipe'],
  });
  serverProcess.stdout.on('data', (d) => process.stdout.write(`[server] ${d}`));
  serverProcess.stderr.on('data', (d) => process.stderr.write(`[server] ${d}`));
  await waitForServer();
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1200,
    height: 800,
    minWidth: 900,
    minHeight: 600,
    title: 'Sistema Mec',
    webPreferences: {
      contextIsolation: true,
      nodeIntegration: false,
      preload: path.join(__dirname, 'preload.js'),
    },
  });
  mainWindow.setMenuBarVisibility(false);
  mainWindow.loadURL(APP_URL);

  // Links externos (WhatsApp etc.) abrem no navegador padrão.
  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (!url.startsWith(APP_URL)) {
      shell.openExternal(url);
      return { action: 'deny' };
    }
    return { action: 'allow' };
  });
}

app.whenReady().then(async () => {
  // Tela de carregamento enquanto o servidor sobe.
  const splash = new BrowserWindow({
    width: 420, height: 320, frame: false, resizable: false, center: true,
  });
  splash.loadFile(path.join(__dirname, 'loading.html'));

  try {
    await startServer();
    createWindow();
    splash.close();
  } catch (err) {
    splash.close();
    dialog.showErrorBox(
      'Erro ao iniciar o Sistema Mec',
      `Não foi possível iniciar o servidor.\n\n${err.message}\n\n` +
        `Verifique se o MySQL está rodando e se o arquivo server/.env está configurado.`
    );
    app.quit();
  }

  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});

app.on('quit', () => {
  if (serverProcess) serverProcess.kill();
});
