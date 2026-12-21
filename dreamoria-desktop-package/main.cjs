const { app, BrowserWindow, dialog } = require('electron');
const { spawn } = require('child_process');
const path = require('path');
const fs = require('fs');

let backendProcess = null;
let isQuitting = false;
const APP_URL = 'http://127.0.0.1:8080/';

function resourcePath(...parts) {
  return app.isPackaged
    ? path.join(process.resourcesPath, ...parts)
    : path.join(__dirname, 'resources', ...parts);
}

async function serverIsReady() {
  try {
    const response = await fetch(APP_URL, { signal: AbortSignal.timeout(1500) });
    return response.ok;
  } catch (_) {
    return false;
  }
}

function startBackend() {
  const jar = resourcePath('backend', 'dreamoria.jar');
  const java = resourcePath('runtime', 'bin', 'java.exe');
  if (!fs.existsSync(jar)) throw new Error('Dreamoria backend JAR was not found: ' + jar);
  if (!fs.existsSync(java)) throw new Error('Bundled Java runtime was not found: ' + java);

  backendProcess = spawn(java, ['-jar', jar, '--server.address=127.0.0.1'], {
    cwd: app.getPath('userData'),
    windowsHide: true,
    stdio: 'ignore'
  });
  backendProcess.on('error', error => console.error('Backend launch error:', error));
  backendProcess.on('exit', code => {
    if (!isQuitting && code !== 0) console.error('Dreamoria backend exited with code:', code);
  });
}

async function waitForBackend(timeoutMs = 90000) {
  const started = Date.now();
  while (Date.now() - started < timeoutMs) {
    if (await serverIsReady()) return;
    if (backendProcess && backendProcess.exitCode !== null) {
      throw new Error('Dreamoria backend stopped while starting. Check that MySQL 8 is running and the dreamoria database is available.');
    }
    await new Promise(resolve => setTimeout(resolve, 1000));
  }
  throw new Error('Dreamoria did not start within 90 seconds. Please check MySQL 8 and try again.');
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
    if (!(await serverIsReady())) startBackend();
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

app.on('before-quit', () => {
  isQuitting = true;
  if (backendProcess && !backendProcess.killed) backendProcess.kill();
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
