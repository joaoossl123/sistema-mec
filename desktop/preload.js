// Preload reservado para futuras integrações nativas (ex.: impressão, arquivos).
// Mantido isolado por segurança (contextIsolation: true).
const { contextBridge } = require('electron');

contextBridge.exposeInMainWorld('desktop', {
  isDesktop: true,
  platform: process.platform,
});
