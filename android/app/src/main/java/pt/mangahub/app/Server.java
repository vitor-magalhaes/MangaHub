package pt.mangahub.app;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

// Responde aos pedidos da interface: passa-os ao computador ou, sem ligação,
// usa o que está guardado no telemóvel
final class Server {

    private static final Pattern PAGE =
            Pattern.compile("/api/manga/(\\d+)/chapters/(\\d+)/pages/(\\d+)");
    private static final Pattern COVER = Pattern.compile("/api/manga/(\\d+)/cover");
    private static final Pattern MANGA = Pattern.compile("/api/manga/(\\d+)");
    private static final Pattern CHAPTERS = Pattern.compile("/api/manga/(\\d+)/chapters");
    private static final Pattern SCORE = Pattern.compile("/api/manga/(\\d+)/score");
    private static final Pattern CHAPTER = Pattern.compile("/api/chapters/(\\d+)");
    private static final Pattern PROGRESS = Pattern.compile("/api/chapters/(\\d+)/progress");
    private static final String MARK_READ = "/api/chapters/read";
    private static final Pattern READING = Pattern.compile("/api/chapters/(\\d+)/reading");

    private static final long SYNC_EVERY = 5 * 60_000L;

    private static Server instance;

    private final Store store;
    private final Pc pc;
    private final Sync sync;
    private final ExecutorService syncThread = Executors.newSingleThreadExecutor();
    private volatile boolean syncQueued;
    private volatile String suggestedAddress;

    private Server(Context context) {
        store = new Store(context);
        pc = new Pc(store);
        sync = new Sync(context, store, pc);
    }

    // A janela e o trabalho em segundo plano partilham o mesmo estado
    static synchronized Server get(Context context) {
        if (instance == null) {
            instance = new Server(context.getApplicationContext());
        }
        return instance;
    }

    Sync getSync() {
        return sync;
    }

    void suggestAddress(String address) {
        suggestedAddress = address == null ? null : Pc.normalize(address);
    }

    void startSync() {
        if (syncQueued || store.getAddress() == null) {
            return;
        }
        syncQueued = true;
        syncThread.execute(() -> {
            syncQueued = false;
            sync.run();
        });
    }

    Reply handle(String method, String url, String body) {
        String path = url.split("\\?")[0];
        try {
            if (path.startsWith("/app/")) {
                return handleApp(method, path, body);
            }
            return method.equals("GET") ? get(path, url) : write(method, path, body);
        } catch (JSONException e) {
            return Reply.error(500, "Os dados guardados no telemóvel têm um erro.");
        }
    }

    // --- Estado e definições da própria app ---

    private Reply handleApp(String method, String path, String body) throws JSONException {
        switch (method + " " + path) {
            case "GET /app/estado":
                return getState();
            case "POST /app/ligar": {
                JSONObject request = new JSONObject(body);
                String error = pc.connect(
                        request.getString("address"), request.getString("password"));
                if (error != null) {
                    return Reply.error(400, error);
                }
                suggestedAddress = null;
                startSync();
                return Reply.empty();
            }
            case "POST /app/limite":
                store.setLimit(new JSONObject(body).getLong("megabytes") * Store.MB);
                startSync();
                return Reply.empty();
            case "POST /app/sincronizar":
                startSync();
                return Reply.empty();
            default:
                return Reply.error(404, "Pedido desconhecido.");
        }
    }

    private Reply getState() throws JSONException {

        if (store.getAddress() == null && suggestedAddress == null) {
            suggestedAddress = Discovery.find(null, null, Pc.DEFAULT_PORT);
        }

        boolean usable = pc.probe();
        if (!usable && !pc.isReachable()) {
            // Em segundo plano, para a app abrir logo; o próximo pedido de
            // estado já usa o endereço novo
            syncThread.execute(pc::locate);
        }
        long sinceSync = System.currentTimeMillis() - store.getLastSync();
        if (usable && !sync.isRunning()
                && (sinceSync > SYNC_EVERY || store.queueLength() > 0)) {
            startSync();
        }

        return Reply.json(new JSONObject()
                .put("address", nullable(store.getAddress()))
                .put("suggestedAddress", nullable(suggestedAddress))
                .put("online", usable)
                .put("sessionExpired", pc.isReachable() && !store.hasSession())
                .put("syncing", sync.isRunning() || syncQueued)
                .put("lastSync", store.getLastSync())
                .put("backupDate", nullable(store.getBackupDate()))
                .put("saved", store.countChapters())
                .put("bytes", store.usedBytes())
                .put("limit", store.getLimit())
                .put("pending", store.queueLength()));
    }

    private static Object nullable(String text) {
        return text == null ? JSONObject.NULL : text;
    }

    // --- Leituras ---

    private Reply get(String path, String url) throws JSONException {

        // Um capítulo guardado abre logo, mesmo com o computador ligado
        Matcher page = PAGE.matcher(path);
        if (page.matches()) {
            byte[] image = store.getPage(number(page, 1), number(page, 2), number(page, 3));
            if (image != null) {
                return new Reply(200, Images.type(image), image);
            }
        }

        Matcher chapter = CHAPTER.matcher(path);
        if (chapter.matches()) {
            store.markOpened(number(chapter, 1));
        }

        if (pc.isUsable()) {
            try {
                Reply reply = pc.call("GET", url, null);
                if (reply.status != 401) {
                    return reply;
                }
            } catch (SocketTimeoutException e) {
                return Reply.error(504, "O computador demorou demasiado a responder.");
            } catch (IOException e) {
                // Segue com o que está guardado
            }
        }
        return offline(path);
    }

    private Reply offline(String path) throws JSONException {

        if (path.equals("/api/suwayomi/status")) {
            return Reply.json(new JSONObject().put("state", "READY"));
        }
        if (path.equals("/api/library")) {
            return Reply.json(store.getLibrary());
        }

        Matcher matcher = COVER.matcher(path);
        if (matcher.matches()) {
            byte[] image = store.getCover(number(matcher, 1));
            return image == null ? notSaved() : new Reply(200, Images.type(image), image);
        }
        matcher = MANGA.matcher(path);
        if (matcher.matches()) {
            return jsonOrNotSaved(store.getManga(number(matcher, 1)));
        }
        matcher = CHAPTERS.matcher(path);
        if (matcher.matches()) {
            return Reply.json(store.getChapters(number(matcher, 1)));
        }
        matcher = CHAPTER.matcher(path);
        if (matcher.matches()) {
            return jsonOrNotSaved(store.openChapter(number(matcher, 1)));
        }
        return needsPc();
    }

    private static Reply jsonOrNotSaved(JSONObject json) {
        return json == null ? notSaved() : Reply.json(json);
    }

    private static Reply notSaved() {
        return Reply.error(404, "Isto não está guardado no telemóvel. Abre o"
                + " MangaHub no computador para o veres.");
    }

    private static Reply needsPc() {
        return Reply.error(503, "Esta página precisa do computador. Abre lá o"
                + " MangaHub, com o telemóvel no Wi-Fi de casa.");
    }

    // --- Gravações ---

    private Reply write(String method, String path, String body) throws JSONException {

        Matcher progress = PROGRESS.matcher(path);
        Matcher score = SCORE.matcher(path);
        boolean canWait = true;

        if (progress.matches()) {
            JSONObject request = new JSONObject(body);
            store.applyProgress(number(progress, 1),
                    request.getInt("page"), request.getBoolean("read"));
        } else if (score.matches()) {
            store.applyScore(number(score, 1), new JSONObject(body).get("score"));
        } else if (!READING.matcher(path).matches()) {
            canWait = false;
        }

        if (pc.isUsable()) {
            try {
                // O que ficou à espera é mais antigo, por isso vai primeiro
                if (!canWait || store.queueLength() == 0 || sync.flushQueue()) {
                    Reply reply = pc.call(method, path, body);
                    if (path.equals(MARK_READ) && reply.ok()) {
                        JSONObject request = new JSONObject(body);
                        store.markRead(request.getJSONArray("chapterIds"),
                                request.getBoolean("read"));
                    }
                    if (!canWait || reply.status < 500 && reply.status != 401) {
                        return reply;
                    }
                }
            } catch (IOException e) {
                // Fica à espera do computador
            }
        }

        if (!canWait) {
            return needsPc();
        }
        store.enqueue(method, path, new JSONObject(body));
        return Reply.empty();
    }

    private static int number(Matcher matcher, int group) {
        return Integer.parseInt(matcher.group(group));
    }
}
