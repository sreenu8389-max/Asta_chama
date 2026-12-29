const { app, BrowserWindow, shell } = require('electron');
const http = require('node:http');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');

const gotLock = app.requestSingleInstanceLock();
if (!gotLock) {
  app.quit();
  process.exit(0);
}

const MIME_TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.mjs': 'application/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.svg': 'image/svg+xml',
  '.ico': 'image/x-icon',
  '.webp': 'image/webp',
  '.woff2': 'font/woff2'
};

let mainWindow = null;
let staticServer = null;

function startLocalStaticServer(webDistDir) {
  return new Promise((resolve, reject) => {
    const server = http.createServer((req, res) => {
      const rawUrl = (req.url || '/').split('?')[0];
      const safeRel = path.normalize(rawUrl).replace(/^(\.\.[/\\])+/, '');
      let filePath = path.join(webDistDir, safeRel === '/' ? 'index.html' : safeRel);
      if (!filePath.startsWith(webDistDir)) {
        res.writeHead(403);
        res.end('Forbidden');
        return;
      }
      if (!fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
        filePath = path.join(webDistDir, 'index.html');
      }
      const ext = path.extname(filePath).toLowerCase();
      res.writeHead(200, { 'Content-Type': MIME_TYPES[ext] || 'application/octet-stream' });
      fs.createReadStream(filePath).pipe(res);
    });
    server.on('error', reject);
    // Bind strictly to loopback 127.0.0.1 so Firebase Auth works cleanly (unlike file://).
    server.listen(0, '127.0.0.1', () => {
      const addr = server.address();
      resolve({ server, url: `http://127.0.0.1:${addr.port}/` });
    });
  });
}

async function createWindow() {
  const webDistDir = path.join(__dirname, 'web-dist');
  const started = await startLocalStaticServer(webDistDir);
  staticServer = started.server;
  const hostName = `${os.hostname() || 'Windows PC'}`.slice(0, 60);
  const appVersion = app.getVersion() || '1.0.0';

  mainWindow = new BrowserWindow({
    width: 1280,
    height: 860,
    minWidth: 820,
    minHeight: 640,
    title: 'Asta Chamma — Easy, Medium & Hard (9×9)',
    backgroundColor: '#17120c',
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      additionalArguments: [`--asta-device=${hostName}`, `--asta-version=${appVersion}`],
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true
    }
  });

  mainWindow.loadURL(started.url);

  // Allow Firebase / Google OAuth popups inside Electron, open other links externally
  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    try {
      const parsed = new URL(url);
      if (
        parsed.hostname.endsWith('google.com') ||
        parsed.hostname.endsWith('firebaseapp.com') ||
        parsed.hostname.endsWith('web.app') ||
        parsed.hostname === '127.0.0.1' ||
        parsed.hostname === 'localhost'
      ) {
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
  if (staticServer) {
    staticServer.close();
    staticServer = null;
  }
  if (process.platform !== 'darwin') app.quit();
});
