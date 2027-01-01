// Dentro da app Android, o código nativo responde aos pedidos da interface:
// fala com o computador ou usa o que está guardado no telemóvel.
const bridge = window.MangaHubApp;
const waiting = new Map();
let lastId = 0;

export const isAndroidApp = Boolean(bridge);

// Chamada pelo código nativo quando a resposta está pronta
window.mangaHubReply = (id, status, text) => {
  waiting.get(id)?.({
    ok: status >= 200 && status < 300,
    status,
    json: async () => JSON.parse(text),
  });
  waiting.delete(id);
};

// O Android não consegue ler o conteúdo dos pedidos PUT e POST, por isso são
// entregues diretamente. O envio continua mesmo que a página seja fechada.
export function sendNative(method, path, body = '') {
  return new Promise((resolve) => {
    lastId += 1;
    waiting.set(String(lastId), resolve);
    bridge.send(String(lastId), method, path, body);
  });
}
