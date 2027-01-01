package pt.mangahub.app;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

// Envia o que foi lido sem computador e guarda os próximos capítulos
final class Sync {

    private static final String TAG = "MangaHub";
    private static final long EXPIRES_AFTER = 7 * 24 * 60 * 60_000L;
    private static final long RETRY_FAILED_AFTER = 60 * 60_000L;
    private static final long MIN_FREE_SPACE = 500 * Store.MB;
    private static final int PARALLEL_SOURCES = 3;
    private static final int PARALLEL_PAGES = 3;
    private static final int REPORT_SECONDS = 20;

    private final Context context;
    private final Store store;
    private final Pc pc;
    private volatile boolean running;
    private volatile boolean cancelled;

    Sync(Context context, Store store, Pc pc) {
        this.context = context;
        this.store = store;
        this.pc = pc;
    }

    boolean isRunning() {
        return running;
    }

    void cancel() {
        cancelled = true;
    }

    // Quem chega durante uma sincronização espera e volta a confirmar
    synchronized void run() {
        cancelled = false;
        running = true;
        try {
            if (pc.probe() || (!pc.isReachable() && pc.locate() && pc.probe())) {
                flushQueue();
                saveBackup();
                download();
            }
        } catch (Pc.UnreachableException e) {
            Log.i(TAG, "O computador desligou-se durante a sincronização", e);
        } catch (IOException | JSONException e) {
            Log.w(TAG, "Sincronização interrompida", e);
        } finally {
            running = false;
            if (pc.isUsable()) {
                report();
            }
        }
    }

    // Devolve false se algum envio ficou por fazer
    boolean flushQueue() throws IOException {
        // Cada envio é independente: um que falhe não prende os outros
        for (JSONObject entry : store.queued()) {
            Reply reply = pc.call(entry.optString("method"),
                    entry.optString("path"), entry.opt("body").toString());
            if (reply.status == 401) {
                return false;
            }
            // Um pedido recusado (4xx) nunca vai ser aceite
            if (reply.status < 500) {
                store.dequeue(entry);
            }
        }
        return store.queueLength() == 0;
    }

    // Uma cópia fora do computador, para o caso de o disco dele falhar
    private void saveBackup() throws IOException {
        try {
            JSONArray backups = pc.getJson("/api/backups").getJSONArray("backups");
            if (backups.length() == 0) {
                return;
            }
            JSONObject newest = backups.getJSONObject(0);
            String name = newest.getString("name");
            if (name.equals(store.getBackupName())) {
                return;
            }
            Reply file = pc.call("GET", "/api/backups/" + name, null);
            if (!file.ok() || file.body.length != newest.getLong("bytes")) {
                throw new IOException("Cópia incompleta: " + file.status);
            }
            store.setBackup(name, BackupFile.write(
                    context, store.getBackupUri(), file.body), newest.getString("at"));
        } catch (Pc.UnreachableException e) {
            throw e;
        } catch (IOException | JSONException e) {
            // Não impede que os capítulos sejam guardados
            Log.w(TAG, "A cópia de segurança falhou", e);
        }
    }

    private void download() throws IOException, JSONException {

        JSONObject plan = pc.getJson("/api/offline/plan");

        Map<Integer, JSONObject> wanted = new LinkedHashMap<>();
        Map<Integer, Integer> newestChapter = new HashMap<>();
        JSONArray items = plan.getJSONArray("chapters");
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            int id = item.getJSONObject("chapter").getInt("id");
            wanted.put(id, item);
            newestChapter.merge(item.getInt("mangaId"), id, Math::max);
        }

        store.removeLeftovers();
        store.updateFrom(plan, wanted.keySet());

        Set<Integer> expired = findExpired(plan, wanted, newestChapter);
        List<Integer> candidates = new ArrayList<>();
        for (Map.Entry<Integer, JSONObject> entry : wanted.entrySet()) {
            if (!expired.contains(entry.getValue().getInt("mangaId"))) {
                candidates.add(entry.getKey());
            }
        }
        Set<Integer> chosen = Selection.choose(
                candidates, store.sizes(), store.getLimit());

        // Lidos no computador, expirados ou sem espaço
        long now = System.currentTimeMillis();
        List<Integer> unwanted = new ArrayList<>();
        for (int id : store.chapterIds()) {
            if (!chosen.contains(id) && !store.isInUse(id, now)) {
                unwanted.add(id);
            }
        }
        store.removeChapters(unwanted);

        boolean complete = downloadChapters(chosen, wanted);
        store.removeUnusedMangas();
        if (complete) {
            store.setLastSync(System.currentTimeMillis());
        }
    }

    private Set<Integer> findExpired(JSONObject plan, Map<Integer, JSONObject> wanted,
            Map<Integer, Integer> newestChapter) throws JSONException {

        long now = System.currentTimeMillis();
        Map<Integer, Long> lastRead = new HashMap<>();
        JSONArray mangas = plan.getJSONArray("mangas");
        for (int i = 0; i < mangas.length(); i++) {
            JSONObject manga = mangas.getJSONObject(i);
            lastRead.put(manga.getJSONObject("details").getInt("id"),
                    manga.isNull("lastReadAt") ? 0
                            : Instant.parse(manga.getString("lastReadAt")).toEpochMilli());
        }

        for (int id : store.chapterIds()) {
            JSONObject item = wanted.get(id);
            if (item == null) {
                continue;
            }
            int mangaId = item.getInt("mangaId");
            long lastUse = Math.max(store.lastUse(id), lastRead.get(mangaId));
            if (now - lastUse > EXPIRES_AFTER) {
                store.expire(mangaId, newestChapter.get(mangaId));
            }
        }

        Set<Integer> expired = new HashSet<>();
        for (Map.Entry<Integer, Integer> entry : newestChapter.entrySet()) {
            int mangaId = entry.getKey();
            if (store.isExpired(mangaId, lastRead.get(mangaId), entry.getValue())) {
                expired.add(mangaId);
            }
        }
        return expired;
    }

    // Capítulos por guardar, por ordem. Nunca entrega dois da mesma fonte ao
    // mesmo tempo: não a sobrecarrega, e uma fonte lenta não atrasa as outras.
    private final class Queue {

        private final List<Integer> left = new ArrayList<>();
        private final Map<Integer, String> sources = new HashMap<>();
        private final Set<String> busy = new HashSet<>();

        Queue(Set<Integer> chosen, Map<Integer, JSONObject> wanted) throws JSONException {
            long retryLimit = System.currentTimeMillis() - RETRY_FAILED_AFTER;
            for (int id : chosen) {
                if (!store.hasChapter(id) && !store.failedSince(id, retryLimit)) {
                    left.add(id);
                    sources.put(id, store.getSource(wanted.get(id).getInt("mangaId")));
                }
            }
        }

        // Devolve null quando não há mais nada a fazer
        synchronized Integer take() throws InterruptedException {
            while (!left.isEmpty()) {
                for (Integer id : left) {
                    if (busy.add(sources.get(id))) {
                        left.remove(id);
                        return id;
                    }
                }
                wait();
            }
            return null;
        }

        synchronized void release(int id) {
            busy.remove(sources.get(id));
            notifyAll();
        }

        synchronized void clear() {
            left.clear();
            notifyAll();
        }
    }

    // Devolve true quando não ficou nada por tentar
    private boolean downloadChapters(Set<Integer> chosen, Map<Integer, JSONObject> wanted)
            throws IOException, JSONException {

        Queue queue = new Queue(chosen, wanted);
        ExecutorService workers = Executors.newFixedThreadPool(PARALLEL_SOURCES);
        ScheduledExecutorService reporter = Executors.newSingleThreadScheduledExecutor();
        reporter.scheduleWithFixedDelay(this::report, 0, REPORT_SECONDS, TimeUnit.SECONDS);

        try {
            List<Callable<Void>> tasks = Collections.nCopies(PARALLEL_SOURCES, () -> {
                work(queue, wanted);
                return null;
            });
            for (Future<Void> result : workers.invokeAll(tasks)) {
                result.get();
            }
            return !cancelled;
        } catch (ExecutionException e) {
            throw e.getCause() instanceof IOException io ? io : new IOException(e.getCause());
        } catch (InterruptedException e) {
            throw new IOException(e);
        } finally {
            reporter.shutdownNow();
            workers.shutdownNow();
        }
    }

    private void work(Queue queue, Map<Integer, JSONObject> wanted)
            throws IOException, InterruptedException {

        ExecutorService pages = Executors.newFixedThreadPool(PARALLEL_PAGES);
        try {
            Integer id;
            while ((id = queue.take()) != null) {
                if (cancelled || store.freeSpace() < MIN_FREE_SPACE
                        || store.usedBytes() >= store.getLimit()) {
                    queue.clear();
                    return;
                }
                try {
                    downloadChapter(id, wanted.get(id), pages);
                } catch (IOException | JSONException e) {
                    // Uma falha passageira não interrompe o resto
                    if (!pc.probe()) {
                        queue.clear();
                        throw new Pc.UnreachableException(e);
                    }
                    Log.w(TAG, "Capítulo " + id + " falhou", e);
                    store.markFailed(id);
                } finally {
                    queue.release(id);
                }
            }
        } finally {
            pages.shutdownNow();
        }
    }

    private void downloadChapter(int id, JSONObject item, ExecutorService executor)
            throws IOException, JSONException {

        saveCover(item.getInt("mangaId"));

        JSONArray pages = pc.getJson("/api/chapters/" + id).getJSONArray("pages");
        if (pages.length() == 0) {
            throw new IOException("Capítulo sem páginas");
        }

        File dir = store.newChapterDir(id);
        List<Future<Integer>> results = new ArrayList<>();
        for (int page = 0; page < pages.length(); page++) {
            String path = pages.getString(page);
            File file = new File(dir, String.valueOf(page));
            Callable<Integer> task = () -> {
                byte[] image = Images.shrink(getPage(path), Images.PAGE_WIDTH);
                Store.write(file, image);
                return image.length;
            };
            results.add(executor.submit(task));
        }

        long bytes = 0;
        IOException failure = null;
        // Espera por todas, para não ficar nenhuma a escrever numa pasta apagada
        for (Future<Integer> result : results) {
            try {
                bytes += result.get();
            } catch (ExecutionException e) {
                failure = e.getCause() instanceof IOException io
                        ? io : new IOException(e.getCause());
                results.forEach(other -> other.cancel(false));
            } catch (CancellationException e) {
                // Já não era preciso
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
        }
        if (failure != null) {
            throw failure;
        }
        store.addChapter(item, pages.length(), bytes, dir);
    }

    // Uma página que falha à primeira costuma vir à segunda
    private byte[] getPage(String path) throws IOException {
        try {
            return pc.getImage(path);
        } catch (Pc.UnreachableException e) {
            throw e;
        } catch (IOException e) {
            return pc.getImage(path);
        }
    }

    private void saveCover(int mangaId) throws IOException {
        JSONObject manga = store.getManga(mangaId);
        if (manga == null || manga.isNull("coverUrl") || store.hasCover(mangaId)) {
            return;
        }
        try {
            store.saveCover(mangaId, Images.shrink(
                    pc.getImage(manga.optString("coverUrl")), Images.COVER_WIDTH));
        } catch (Pc.UnreachableException e) {
            throw e;
        } catch (IOException e) {
            Log.w(TAG, "Capa " + mangaId + " falhou", e);
        }
    }

    // Para o computador saber se pode ser desligado
    private void report() {
        try {
            pc.call("POST", "/api/offline/report", new JSONObject()
                    .put("saved", store.countChapters())
                    .put("bytes", store.usedBytes())
                    .put("syncing", running).toString());
        } catch (IOException | JSONException e) {
            Log.i(TAG, "O computador não recebeu o estado", e);
        }
    }
}
