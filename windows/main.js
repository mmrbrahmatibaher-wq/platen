// Platen for Windows. The web app is served from the stable origin platen://app so
// localStorage survives restarts. A random localhost port would change the origin every launch.
const { app, BrowserWindow, protocol, session, net } = require('electron');
const fs = require('fs');
const path = require('path');
const { pathToFileURL } = require('url');

const TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json',
  '.webmanifest': 'application/manifest+json',
  '.png': 'image/png',
  '.webp': 'image/webp',
  '.svg': 'image/svg+xml',
  '.ttf': 'font/ttf',
  '.wav': 'audio/wav',
  '.txt': 'text/plain; charset=utf-8',
};

protocol.registerSchemesAsPrivileged([{
  scheme: 'platen',
  privileges: { standard: true, secure: true, supportFetchAPI: true, corsEnabled: true, stream: true },
}]);

function mime(file) {
  return TYPES[path.extname(file).toLowerCase()] || 'application/octet-stream';
}

function serveApp() {
  const root = path.join(__dirname, 'web');
  protocol.handle('platen', (request) => {
    const url = new URL(request.url);
    let urlPath = decodeURIComponent(url.pathname || '/');
    if (urlPath === '/' || urlPath === '') urlPath = '/index.html';
    const file = path.normalize(path.join(root, urlPath));
    if (!file.startsWith(root)) return new Response('Forbidden', { status: 403 });
    if (!fs.existsSync(file) || fs.statSync(file).isDirectory()) return new Response('Not found', { status: 404 });
    return net.fetch(pathToFileURL(file).href).then((res) => {
      const headers = new Headers(res.headers);
      headers.set('Content-Type', mime(file));
      return new Response(res.body, { status: res.status, headers });
    });
  });
}

function createWindow() {
  const win = new BrowserWindow({
    width: 1280,
    height: 860,
    minWidth: 720,
    minHeight: 520,
    backgroundColor: '#1D1A15',
    autoHideMenuBar: true,
    icon: path.join(__dirname, 'icon.png'),
    webPreferences: { contextIsolation: true, nodeIntegration: false, sandbox: true },
  });
  win.loadURL('platen://app/index.html');
}

app.whenReady().then(() => {
  serveApp();
  session.defaultSession.on('will-download', (_event, item) => {
    item.setSaveDialogOptions({ defaultPath: item.getFilename() });
  });
  createWindow();
  app.on('activate', () => { if (BrowserWindow.getAllWindows().length === 0) createWindow(); });
});

app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit(); });
