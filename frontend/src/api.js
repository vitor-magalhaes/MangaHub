import { isAndroidApp, sendNative } from './androidApp';

function send(path, options) {
  return isAndroidApp && options?.method
    ? sendNative(options.method, path, options.body)
    : fetch(path, options);
}

// Todos os pedidos passam pelo nosso backend
async function request(path, options) {
  const response = await send(path, options).catch(() => {
    throw new Error(
      'Não foi possível falar com o MangaHub. Confirma que está aberto no computador.'
    );
  });

  // A sessão terminou: ao recarregar aparece o pedido da palavra-passe
  if (response.status === 401 && !path.startsWith('/api/access')) {
    window.location.reload();
  }

  if (!response.ok) {
    const error = await response.json().catch(() => null);
    throw new Error(
      error?.message || 'Erro ao comunicar com o backend.'
    );
  }

  return response;
}

// Última gravação em curso; as leituras esperam por ela para virem atualizadas
let pendingSave = Promise.resolve();

async function getJson(path) {
  await pendingSave;
  const response = await request(path);
  return response.json();
}

function postJson(path, body) {
  return request(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
}

function putJson(path, body) {
  // Uma gravação de cada vez, para chegarem ao backend pela ordem certa
  const save = pendingSave.then(() =>
    request(path, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
      // Permite terminar o pedido mesmo que a janela seja fechada
      keepalive: true,
    })
  );
  pendingSave = save.catch(() => {});
  return save;
}

export function searchMangas(sourceId, query, page = 1) {
  const params = new URLSearchParams({ sourceId, query, page });
  return getJson(`/api/manga/search?${params}`);
}

export function getAccess() {
  return getJson('/api/access');
}

export function login(password) {
  return postJson('/api/access/login', { password });
}

// Estes quatro pedidos são respondidos pela própria app Android
export function getAppState() {
  return getJson('/app/estado');
}

export function connectToComputer(address, password) {
  return postJson('/app/ligar', { address, password });
}

export function saveAppLimit(megabytes) {
  return postJson('/app/limite', { megabytes });
}

export function startAppSync() {
  return postJson('/app/sincronizar', {});
}

export async function hasAndroidApp() {
  const response = await fetch('/MangaHub.apk', { method: 'HEAD' });
  return response.ok;
}

export function getPhoneSync() {
  return getJson('/api/phone/sync');
}

export function getPhone() {
  return getJson('/api/phone');
}

export async function setPhonePassword(password) {
  const response = await putJson('/api/phone/password', { password });
  return response.json();
}

export async function disablePhone() {
  const response = await request('/api/phone', { method: 'DELETE' });
  return response.json();
}

export function getStats() {
  return getJson('/api/stats');
}

export function logReading(chapterId, reading) {
  // Perder um registo de tempo não deve interromper a leitura
  request(`/api/chapters/${chapterId}/reading`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(reading),
    keepalive: true,
  }).catch(() => {});
}

export function getSuwayomiStatus() {
  return getJson('/api/suwayomi/status');
}

export function startSuwayomi() {
  return request('/api/suwayomi/start', { method: 'POST' });
}

export function getSources() {
  return getJson('/api/sources');
}

export function getLibrary() {
  return getJson('/api/library');
}

export function getHistory(page = 1) {
  return getJson(`/api/history?page=${page}`);
}

export function getUpdates() {
  return getJson('/api/updates');
}

export function getUpdateStatus() {
  return getJson('/api/updates/status');
}

export function checkForUpdates() {
  return request('/api/updates/check', { method: 'POST' });
}

export function saveScore(mangaId, score) {
  return putJson(`/api/manga/${mangaId}/score`, { score });
}

export function saveInLibrary(mangaId, inLibrary) {
  return putJson(`/api/manga/${mangaId}/library`, { inLibrary });
}

export function saveRead(chapterIds, read) {
  return putJson('/api/chapters/read', { chapterIds, read });
}

export function getBackups() {
  return getJson('/api/backups');
}

export function createBackup() {
  return request('/api/backups', { method: 'POST' });
}

export function restoreBackup(name) {
  return request(`/api/backups/${name}/restore`, { method: 'POST' });
}

export function restoreBackupFile(file) {
  const body = new FormData();
  body.append('file', file);
  return request('/api/backups/restore', { method: 'POST', body });
}

export function openChapter(id) {
  return getJson(`/api/chapters/${id}`);
}

export function saveProgress(chapterId, { page, read }) {
  return putJson(`/api/chapters/${chapterId}/progress`, { page, read });
}

export function getManga(id) {
  return getJson(`/api/manga/${id}`);
}

export function getChapters(id) {
  return getJson(`/api/manga/${id}/chapters`);
}
