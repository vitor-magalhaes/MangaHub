package pt.mangahub.app;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

// Tudo o que fica guardado no telemóvel: a ligação ao computador, os
// capítulos e o que foi lido sem ligação. Fica na pasta privada da app.
final class Store {

    static final long MB = 1024 * 1024;
    private static final long DEFAULT_LIMIT = 500 * MB;

    // Um capítulo aberto há pouco pode ainda estar a ser lido
    private static final long IN_USE = 30 * 60_000L;

    private final File root;
    private final File chaptersDir;
    private final File coversDir;
    private final File stateFile;
    private final JSONObject state;

    Store(Context context) {
        root = new File(context.getFilesDir(), "mangahub");
        chaptersDir = new File(root, "capitulos");
        coversDir = new File(root, "capas");
        stateFile = new File(root, "estado.json");
        chaptersDir.mkdirs();
        coversDir.mkdirs();
        state = load();
    }

    private JSONObject load() {
        try {
            if (stateFile.exists()) {
                return new JSONObject(new String(
                        read(stateFile), StandardCharsets.UTF_8));
            }
        } catch (IOException | JSONException e) {
            Log.e("MangaHub", "Estado ilegível, começa de novo", e);
        }
        return new JSONObject();
    }

    private void save() {
        try {
            // Escreve ao lado e troca, para nunca deixar o ficheiro a meio
            File temporary = new File(root, "estado.tmp");
            try (FileOutputStream output = new FileOutputStream(temporary)) {
                output.write(state.toString().getBytes(StandardCharsets.UTF_8));
                output.getFD().sync();
            }
            Files.move(temporary.toPath(), stateFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Log.e("MangaHub", "Não foi possível guardar o estado", e);
        }
    }

    private void put(JSONObject object, String key, Object value) {
        try {
            object.put(key, value);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private JSONObject section(String name) {
        JSONObject section = state.optJSONObject(name);
        if (section == null) {
            section = new JSONObject();
            put(state, name, section);
        }
        return section;
    }

    private static List<String> keys(JSONObject object) {
        List<String> keys = new ArrayList<>();
        for (Iterator<String> it = object.keys(); it.hasNext();) {
            keys.add(it.next());
        }
        return keys;
    }

    // --- Ligação e definições ---

    synchronized String getAddress() {
        return state.optString("address", null);
    }

    synchronized String getToken() {
        return state.optString("token", null);
    }

    synchronized boolean hasSession() {
        return getToken() != null && state.optBoolean("session");
    }

    synchronized void setConnection(String address, String token) {
        put(state, "address", address);
        put(state, "token", token);
        put(state, "session", true);
        save();
    }

    synchronized void setSessionValid(boolean valid) {
        if (state.optBoolean("session") != valid) {
            put(state, "session", valid);
            save();
        }
    }

    // O computador mudou de endereço; a sessão é a mesma
    synchronized void setAddress(String address) {
        put(state, "address", address);
        save();
    }

    synchronized String getBackupName() {
        return state.optString("backupName", null);
    }

    synchronized String getBackupUri() {
        return state.optString("backupUri", null);
    }

    synchronized String getBackupDate() {
        return state.optString("backupDate", null);
    }

    synchronized void setBackup(String name, String uri, String date) {
        put(state, "backupName", name);
        put(state, "backupUri", uri);
        put(state, "backupDate", date);
        save();
    }

    synchronized long getLimit() {
        return state.optLong("limit", DEFAULT_LIMIT);
    }

    synchronized void setLimit(long bytes) {
        put(state, "limit", bytes);
        save();
    }

    synchronized long getLastSync() {
        return state.optLong("lastSync");
    }

    synchronized void setLastSync(long time) {
        put(state, "lastSync", time);
        save();
    }

    // --- Capítulos guardados ---

    synchronized int countChapters() {
        return section("chapters").length();
    }

    synchronized long usedBytes() {
        long total = 0;
        JSONObject chapters = section("chapters");
        for (String id : keys(chapters)) {
            total += chapters.optJSONObject(id).optLong("bytes");
        }
        return total;
    }

    synchronized boolean hasChapter(int id) {
        return section("chapters").has(String.valueOf(id));
    }

    synchronized List<Integer> chapterIds() {
        List<Integer> ids = new ArrayList<>();
        for (String id : keys(section("chapters"))) {
            ids.add(Integer.valueOf(id));
        }
        return ids;
    }

    synchronized boolean isInUse(int id, long now) {
        JSONObject chapter = section("chapters").optJSONObject(String.valueOf(id));
        return chapter != null && now - chapter.optLong("openedAt") < IN_USE;
    }

    // Última vez que houve razões para manter o capítulo
    synchronized long lastUse(int id) {
        JSONObject chapter = section("chapters").optJSONObject(String.valueOf(id));
        return Math.max(chapter.optLong("savedAt"), chapter.optLong("openedAt"));
    }

    File newChapterDir(int id) throws IOException {
        File dir = new File(chaptersDir, id + ".tmp");
        delete(dir);
        if (!dir.mkdirs()) {
            throw new IOException("Não foi possível criar " + dir);
        }
        return dir;
    }

    synchronized void addChapter(JSONObject item, int pages, long bytes, File dir)
            throws IOException, JSONException {

        int id = item.getJSONObject("chapter").getInt("id");
        File target = new File(chaptersDir, String.valueOf(id));
        delete(target);
        Files.move(dir.toPath(), target.toPath());

        JSONObject chapter = new JSONObject(item.toString());
        chapter.put("pages", pages);
        chapter.put("bytes", bytes);
        chapter.put("savedAt", System.currentTimeMillis());
        section("chapters").put(String.valueOf(id), chapter);
        section("sizes").put(String.valueOf(id), bytes);
        section("failed").remove(String.valueOf(id));
        save();
    }

    synchronized void removeChapters(List<Integer> ids) {
        if (ids.isEmpty()) {
            return;
        }
        for (int id : ids) {
            section("chapters").remove(String.valueOf(id));
        }
        save();
        for (int id : ids) {
            delete(new File(chaptersDir, String.valueOf(id)));
        }
    }

    // Restos de uma transferência interrompida
    synchronized void removeLeftovers() {
        File[] files = chaptersDir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (!section("chapters").has(file.getName())) {
                delete(file);
            }
        }
    }

    // Tamanhos já conhecidos, também dos capítulos que já foram apagados
    synchronized Map<Integer, Long> sizes() {
        Map<Integer, Long> sizes = new HashMap<>();
        JSONObject saved = section("sizes");
        for (String id : keys(saved)) {
            sizes.put(Integer.valueOf(id), saved.optLong(id));
        }
        return sizes;
    }

    // Atualiza o que já existe com os dados do computador. O progresso feito
    // no telemóvel entretanto não pode recuar.
    synchronized void updateFrom(JSONObject plan, Set<Integer> planIds)
            throws JSONException {

        JSONObject mangas = section("mangas");
        JSONArray planMangas = plan.getJSONArray("mangas");
        for (int i = 0; i < planMangas.length(); i++) {
            JSONObject manga = planMangas.getJSONObject(i);
            mangas.put(manga.getJSONObject("details").getString("id"), manga);
        }

        JSONObject chapters = section("chapters");
        JSONArray planChapters = plan.getJSONArray("chapters");
        for (int i = 0; i < planChapters.length(); i++) {
            JSONObject item = planChapters.getJSONObject(i);
            JSONObject fresh = item.getJSONObject("chapter");
            JSONObject saved = chapters.optJSONObject(fresh.getString("id"));
            if (saved == null) {
                continue;
            }
            JSONObject old = saved.getJSONObject("chapter");
            JSONObject merged = new JSONObject(fresh.toString());
            merged.put("read", old.getBoolean("read") || fresh.getBoolean("read"));
            merged.put("lastPageRead", Math.max(
                    old.getInt("lastPageRead"), fresh.getInt("lastPageRead")));
            saved.put("chapter", merged);
            saved.put("order", item.getInt("order"));
        }

        for (String name : List.of("sizes", "failed")) {
            JSONObject section = section(name);
            for (String id : keys(section)) {
                if (!planIds.contains(Integer.valueOf(id)) && !chapters.has(id)) {
                    section.remove(id);
                }
            }
        }
        save();
    }

    // Mangas de que já não há capítulos deixam de ocupar espaço
    synchronized void removeUnusedMangas() {
        JSONObject mangas = section("mangas");
        for (String id : keys(mangas)) {
            if (chaptersOf(Integer.parseInt(id)).isEmpty()) {
                mangas.remove(id);
                new File(coversDir, id).delete();
            }
        }
        save();
    }

    // --- Mangas que expiraram por não serem lidos ---

    synchronized void expire(int mangaId, int lastKnownChapter) throws JSONException {
        section("expired").put(String.valueOf(mangaId), new JSONObject()
                .put("at", System.currentTimeMillis())
                .put("lastChapter", lastKnownChapter));
        save();
    }

    // Volta a guardar quando o manga é lido ou sai um capítulo novo
    synchronized boolean isExpired(int mangaId, long lastReadAt, int newestChapter) {
        JSONObject expired = section("expired").optJSONObject(String.valueOf(mangaId));
        if (expired == null) {
            return false;
        }
        if (lastReadAt > expired.optLong("at")
                || newestChapter > expired.optInt("lastChapter")) {
            section("expired").remove(String.valueOf(mangaId));
            save();
            return false;
        }
        return true;
    }

    // --- Capítulos que falharam ---

    synchronized boolean failedSince(int id, long time) {
        return section("failed").optLong(String.valueOf(id)) > time;
    }

    synchronized void markFailed(int id) {
        put(section("failed"), String.valueOf(id), System.currentTimeMillis());
        save();
    }

    // --- Capas e páginas ---

    boolean hasCover(int mangaId) {
        return new File(coversDir, String.valueOf(mangaId)).exists();
    }

    void saveCover(int mangaId, byte[] image) throws IOException {
        write(new File(coversDir, String.valueOf(mangaId)), image);
    }

    byte[] getCover(int mangaId) {
        return readOrNull(new File(coversDir, String.valueOf(mangaId)));
    }

    byte[] getPage(int mangaId, int order, int page) {
        String id = null;
        synchronized (this) {
            for (JSONObject chapter : chaptersOf(mangaId)) {
                if (chapter.optInt("order") == order) {
                    id = chapter.optJSONObject("chapter").optString("id");
                }
            }
        }
        return id == null ? null
                : readOrNull(new File(new File(chaptersDir, id), String.valueOf(page)));
    }

    // --- Respostas sem computador, no formato do backend ---

    private List<JSONObject> chaptersOf(int mangaId) {
        List<JSONObject> result = new ArrayList<>();
        JSONObject chapters = section("chapters");
        for (String id : keys(chapters)) {
            JSONObject chapter = chapters.optJSONObject(id);
            if (chapter.optInt("mangaId") == mangaId) {
                result.add(chapter);
            }
        }
        result.sort(Comparator.comparingInt(chapter -> chapter.optInt("order")));
        return result;
    }

    synchronized JSONArray getLibrary() throws JSONException {
        List<JSONObject> library = new ArrayList<>();
        JSONObject mangas = section("mangas");
        for (String id : keys(mangas)) {
            List<JSONObject> chapters = chaptersOf(Integer.parseInt(id));
            if (chapters.isEmpty()) {
                continue;
            }
            int unread = 0;
            for (JSONObject chapter : chapters) {
                if (!chapter.getJSONObject("chapter").getBoolean("read")) {
                    unread++;
                }
            }
            JSONObject manga = mangas.getJSONObject(id);
            JSONObject details = manga.getJSONObject("details");
            library.add(new JSONObject()
                    .put("id", details.getInt("id"))
                    .put("title", details.getString("title"))
                    .put("coverUrl", details.opt("coverUrl"))
                    .put("sourceName", manga.opt("sourceName"))
                    .put("unreadCount", unread));
        }
        library.sort(Comparator.comparing(
                manga -> manga.optString("title"), String.CASE_INSENSITIVE_ORDER));
        return new JSONArray(library);
    }

    synchronized JSONObject getManga(int id) {
        JSONObject manga = section("mangas").optJSONObject(String.valueOf(id));
        return manga == null ? null : manga.optJSONObject("details");
    }

    synchronized String getSource(int mangaId) {
        JSONObject manga = section("mangas").optJSONObject(String.valueOf(mangaId));
        return manga == null ? "" : manga.optString("sourceName");
    }

    // Do mais recente para o mais antigo, como no computador
    synchronized JSONArray getChapters(int mangaId) {
        JSONArray result = new JSONArray();
        List<JSONObject> chapters = chaptersOf(mangaId);
        for (int i = chapters.size() - 1; i >= 0; i--) {
            result.put(chapters.get(i).optJSONObject("chapter"));
        }
        return result;
    }

    synchronized JSONObject openChapter(int id) throws JSONException {
        JSONObject saved = section("chapters").optJSONObject(String.valueOf(id));
        if (saved == null) {
            return null;
        }

        int mangaId = saved.getInt("mangaId");
        JSONObject chapter = saved.getJSONObject("chapter");
        JSONArray pages = new JSONArray();
        for (int page = 0; page < saved.getInt("pages"); page++) {
            pages.put("/api/manga/" + mangaId + "/chapters/"
                    + saved.getInt("order") + "/pages/" + page);
        }

        Object previous = JSONObject.NULL;
        Object next = JSONObject.NULL;
        List<JSONObject> chapters = chaptersOf(mangaId);
        int index = chapters.indexOf(saved);
        if (index > 0) {
            previous = chapters.get(index - 1).getJSONObject("chapter").getInt("id");
        }
        if (index < chapters.size() - 1) {
            next = chapters.get(index + 1).getJSONObject("chapter").getInt("id");
        }

        return new JSONObject()
                .put("id", id)
                .put("name", chapter.opt("name"))
                .put("mangaId", mangaId)
                .put("mangaTitle", getManga(mangaId).getString("title"))
                .put("pages", pages)
                .put("lastPageRead", chapter.getInt("lastPageRead"))
                .put("read", chapter.getBoolean("read"))
                .put("previousChapterId", previous)
                .put("nextChapterId", next);
    }

    synchronized void markOpened(int id) {
        JSONObject saved = section("chapters").optJSONObject(String.valueOf(id));
        if (saved != null) {
            put(saved, "openedAt", System.currentTimeMillis());
            save();
        }
    }

    synchronized void applyProgress(int id, int page, boolean read) {
        JSONObject saved = section("chapters").optJSONObject(String.valueOf(id));
        if (saved == null) {
            return;
        }
        JSONObject chapter = saved.optJSONObject("chapter");
        put(chapter, "lastPageRead", page);
        put(chapter, "read", read || chapter.optBoolean("read"));
        put(saved, "openedAt", System.currentTimeMillis());
        save();
    }

    // Marcado à mão, por isso também pode voltar a não lido
    synchronized void markRead(JSONArray ids, boolean read) {
        for (int i = 0; i < ids.length(); i++) {
            JSONObject saved = section("chapters").optJSONObject(ids.optString(i));
            if (saved != null) {
                JSONObject chapter = saved.optJSONObject("chapter");
                put(chapter, "read", read);
                if (!read) {
                    put(chapter, "lastPageRead", 0);
                }
            }
        }
        save();
    }

    synchronized void applyScore(int mangaId, Object score) {
        JSONObject details = getManga(mangaId);
        if (details != null) {
            put(details, "score", score);
            save();
        }
    }

    // --- Envios à espera do computador ---

    private JSONArray queue() {
        JSONArray queue = state.optJSONArray("queue");
        if (queue == null) {
            queue = new JSONArray();
            put(state, "queue", queue);
        }
        return queue;
    }

    synchronized int queueLength() {
        return queue().length();
    }

    synchronized List<JSONObject> queued() {
        List<JSONObject> result = new ArrayList<>();
        for (int i = 0; i < queue().length(); i++) {
            result.add(queue().optJSONObject(i));
        }
        return result;
    }

    // Um progresso ou uma pontuação mais recente substitui o anterior
    synchronized void enqueue(String method, String path, JSONObject body)
            throws JSONException {

        if (path.contains("/chapters/")) {
            body.put("at", Instant.now().toString());
        }
        if (method.equals("PUT")) {
            for (JSONObject entry : queued()) {
                if (entry.getString("path").equals(path)) {
                    JSONObject old = entry.getJSONObject("body");
                    if (old.optBoolean("read")) {
                        // Guarda a hora a que o capítulo foi acabado
                        body = old;
                    }
                    dequeue(entry);
                }
            }
        }
        queue().put(new JSONObject()
                .put("method", method).put("path", path).put("body", body));
        save();
    }

    synchronized void dequeue(JSONObject entry) {
        JSONArray queue = queue();
        for (int i = 0; i < queue.length(); i++) {
            if (queue.opt(i) == entry) {
                queue.remove(i);
                save();
                return;
            }
        }
    }

    // --- Ficheiros ---

    long freeSpace() {
        return root.getUsableSpace();
    }

    static void write(File file, byte[] bytes) throws IOException {
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(bytes);
        }
    }

    private static byte[] read(File file) throws IOException {
        return Pc.readAll(new FileInputStream(file));
    }

    private static byte[] readOrNull(File file) {
        try {
            return file.exists() ? read(file) : null;
        } catch (IOException e) {
            return null;
        }
    }

    private static void delete(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                delete(child);
            }
        }
        file.delete();
    }
}
