const { app, BrowserWindow, shell } = require('electron');
const path = require('node:path');

const gotLock = app.requestSingleInstanceLock();
if (!gotLock) {
  app.quit();
  process.exit(0);
}

let mainWindow = null;

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1220,
    height: 820,
    minWidth: 780,
    minHeight: 620,
    title: 'Asta Chamma — Pedda Asta Chamma (9×9)',
    backgroundColor: '#17120c',
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true
    }
  });

  // Load bundled web app built by Vite with VITE_BASE_PATH=./
  mainWindow.loadFile(path.join(__dirname, 'web-dist', 'index.html'));

  // Open external links (e.g., 123pdfworld.com, Google OAuth popups) safely
  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    try {
      const parsed = new URL(url);
      if (parsed.hostname.endsWith('google.com') || parsed.hostname.endsWith('firebaseapp.com')) {
        return { action: 'allow' };
      }
      shell.openExternal(url);
    } catch {
      // Ignore malformed URLs
    }
    return { action: 'deny' };
  });

  mainWindow.on('closed', () => {
    mainWindow = null;
  });
}

app.on('second-instance', () => {
  if (mainWindow) {
    if (mainWindow.isMinimized()) mainWindow.restore();
    mainWindow.focus();
  }
});

app.whenReady().then(() => {
  createWindow();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
