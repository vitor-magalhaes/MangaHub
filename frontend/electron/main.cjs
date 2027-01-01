const { app, BrowserWindow, dialog, Menu, nativeTheme, shell } = require('electron');
const { spawn } = require('node:child_process');
const path = require('node:path');

// "npm run electron:dev" usa o Vite e um backend já abertos
const isDev = process.argv.includes('--dev');

const BACKEND_URL = 'http://localhost:8081';
const APP_URL = isDev ? 'http://localhost:5173' : BACKEND_URL;

const ROOT = path.join(__dirname, '..', '..');
const BACKEND_JAR = path.join(
  ROOT,
  'mangahub-backend/target/mangahub-backend-0.0.1-SNAPSHOT.jar'
);
// A interface e, se já tiver sido compilada, a app Android
const STATIC_DIRS = ['frontend/dist', 'android/dist'];

const START_TIMEOUT = 60_000;
const STOP_TIMEOUT = 20_000;
const PHONE_POLL = 3000;

let mainWindow = null;
let backend = null;
let stopping = false;

const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function isBackendReady() {
  try {
    const response = await fetch(`${BACKEND_URL}/api/suwayomi/status`);
    return response.ok;
  } catch {
    return false;
  }
}

function startBackend() {
  // O backend sai sozinho quando o stdin é fechado, mesmo se a janela falhar
  backend = spawn(
    'java',
    [
      '-jar',
      BACKEND_JAR,
      '--mangahub.exit-with-parent=true',
      `--spring.web.resources.static-locations=${STATIC_DIRS.map(
        (dir) => `file:${path.join(ROOT, dir).replaceAll('\\', '/')}/`
      ).join(',')}`,
    ],
    { stdio: ['pipe', 'ignore', 'ignore'], windowsHide: true }
  );

  // Sem Java instalado, o processo nem chega a arrancar
  backend.on('error', () => {
    backend = null;
  });
  backend.on('exit', () => {
    backend = null;
  });
}

async function waitForBackend() {
  const deadline = Date.now() + START_TIMEOUT;

  while (Date.now() < deadline) {
    if (await isBackendReady()) return true;
    if (!backend) return false;
    await wait(250);
  }

  return false;
}

// Capítulos que o telemóvel já guardou, ou null se não estiver a guardar
async function getPhoneSync() {
  try {
    const response = await fetch(`${BACKEND_URL}/api/phone/sync`, {
      signal: AbortSignal.timeout(1000),
    });
    const sync = await response.json();
    return sync.syncing ? sync : null;
  } catch {
    return null;
  }
}

// Devolve true quando a janela pode fechar
async function confirmClose() {
  const sync = await getPhoneSync();
  if (!sync || !mainWindow) return true;

  const { response } = await dialog.showMessageBox(mainWindow, {
    type: 'question',
    title: 'MangaHub',
    message: 'O telemóvel ainda está a guardar capítulos',
    detail:
      `Já guardou ${sync.saved}. Se esperares, o MangaHub fecha sozinho ` +
      'assim que acabar.',
    buttons: ['Fechar quando acabar', 'Fechar já', 'Cancelar'],
    defaultId: 0,
    cancelId: 2,
    noLink: true,
  });

  if (response === 2) return false;
  if (response === 0) {
    mainWindow?.minimize();
    while (await getPhoneSync()) await wait(PHONE_POLL);
  }
  return true;
}

async function stopBackend() {
  if (!backend) return;

  const exited = new Promise((resolve) => backend.once('exit', resolve));
  backend.stdin.end();
  await Promise.race([exited, wait(STOP_TIMEOUT)]);
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1360,
    height: 860,
    minWidth: 900,
    minHeight: 600,
    title: 'MangaHub',
    icon: path.join(__dirname, 'icon.png'),
    backgroundColor: '#100f0e',
    webPreferences: {
      nodeIntegration: false,
      contextIsolation: true,
    },
  });

  let closing = false;
  mainWindow.on('close', (event) => {
    // Um backend que já estava aberto continua ligado depois de fechar
    if (!backend || closing) return;

    event.preventDefault();
    closing = true;
    confirmClose().then((confirmed) => {
      if (confirmed) mainWindow?.destroy();
      else closing = false;
    });
  });

  mainWindow.on('closed', () => {
    mainWindow = null;
  });

  // As ligações externas abrem no navegador, não dentro da app
  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('https://')) shell.openExternal(url);
    return { action: 'deny' };
  });
}

async function launch() {
  nativeTheme.themeSource = 'dark';
  if (!isDev) Menu.setApplicationMenu(null);

  createWindow();

  if (!isDev) {
    await mainWindow.loadFile(path.join(__dirname, 'loading.html'));

    if (!(await isBackendReady())) {
      startBackend();

      if (!(await waitForBackend())) {
        mainWindow?.loadFile(path.join(__dirname, 'loading.html'), {
          hash: 'erro',
        });
        return;
      }
    }
  }

  mainWindow?.loadURL(APP_URL);
}

// Abrir a app outra vez mostra a janela que já existe
if (app.requestSingleInstanceLock()) {
  app.on('second-instance', () => {
    if (!mainWindow) return;
    if (mainWindow.isMinimized()) mainWindow.restore();
    mainWindow.focus();
  });

  app.whenReady().then(launch);

  app.on('window-all-closed', () => app.quit());

  // Espera que o backend e o Suwayomi fechem antes de sair
  app.on('before-quit', (event) => {
    if (!backend || stopping) return;

    event.preventDefault();
    stopping = true;
    stopBackend().finally(() => app.quit());
  });
} else {
  app.quit();
}
