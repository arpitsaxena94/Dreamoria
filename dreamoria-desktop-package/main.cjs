const { app, BrowserWindow, dialog } = require('electron');
const path = require('path');

let isQuitting = false;
const APP_URL = 'https://dreamoria.onrender.com/';

async function serverIsReady() {
  try {
    const response = await fetch(APP_URL, { signal: AbortSignal.timeout(1500) });
    return response.ok;
  } catch (_) {
    return false;
  }
}

async function waitForBackend(timeoutMs = 90000) {
  const started = Date.now();
  while (Date.now() - started < timeoutMs) {
    if (await serverIsReady()) return;
    await new Promise(resolve => setTimeout(resolve, 1000));
  }
  throw new Error('Dreamoria online service is not responding. Check your internet connection and try again.');
}

async function createWindow() {
  const win = new BrowserWindow({
    width: 1440,
    height: 920,
    minWidth: 900,
    minHeight: 650,
    autoHideMenuBar: true,
    title: 'Dreamoria',
    backgroundColor: '#171526',
    webPreferences: { contextIsolation: true, nodeIntegration: false }
  });
  await win.loadURL(APP_URL);
}

app.whenReady().then(async () => {
  try {
    await waitForBackend();
    await createWindow();
  } catch (error) {
    dialog.showErrorBox('Dreamoria could not start', error.message);
    app.quit();
  }
  app.on('activate', async () => {
    if (BrowserWindow.getAllWindows().length === 0) {
      try { await createWindow(); }
      catch (error) { dialog.showErrorBox('Dreamoria error', error.message); }
    }
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
