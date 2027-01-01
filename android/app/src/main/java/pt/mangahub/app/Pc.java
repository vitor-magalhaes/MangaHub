package pt.mangahub.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import org.json.JSONException;
import org.json.JSONObject;

// Fala com o MangaHub do computador
final class Pc {

    // O computador está desligado, ou o telemóvel está fora de casa
    static final class UnreachableException extends IOException {
        UnreachableException(Throwable cause) {
            super("Sem ligação ao computador", cause);
        }
    }

    static final int DEFAULT_PORT = 8081;

    private static final int CONNECT_TIMEOUT = 2_000;
    // A extensão pode demorar a encontrar as páginas de um capítulo
    private static final int READ_TIMEOUT = 60_000;
    private static final int IMAGE_TIMEOUT = 30_000;
    private static final int PROBE_TIMEOUT = 5_000;
    private static final String COOKIE = "mangahub_session";

    private static final long SEARCH_EVERY = 60_000;

    private final Store store;
    private long lastSearch;
    // reachable: o MangaHub responde; online: o Suwayomi também está pronto
    private volatile boolean reachable;
    private volatile boolean online;

    Pc(Store store) {
        this.store = store;
    }

    boolean isUsable() {
        return online && store.hasSession();
    }

    boolean isReachable() {
        return reachable;
    }

    // Confirma se o computador responde e se a sessão ainda é válida
    boolean probe() {
        if (store.getAddress() == null) {
            return false;
        }
        try {
            Reply reply = send(store.getAddress(), "GET", "/api/access", null, PROBE_TIMEOUT);
            boolean allowed = reply.ok() && reply.toJson().getBoolean("allowed");
            reachable = reply.ok();
            if (reachable) {
                store.setSessionValid(allowed);
            }
            online = allowed && isSuwayomiReady();
        } catch (IOException | JSONException e) {
            reachable = false;
            online = false;
        }
        return isUsable();
    }

    private boolean isSuwayomiReady() throws IOException, JSONException {
        Reply reply = send(store.getAddress(), "GET", "/api/suwayomi/status",
                null, PROBE_TIMEOUT);
        return reply.ok() && reply.toJson().getString("state").equals("READY");
    }

    // Procura o computador na rede quando deixou de responder no endereço
    // conhecido. Devolve true se o encontrou noutro sítio.
    synchronized boolean locate() {
        String address = store.getAddress();
        long now = System.currentTimeMillis();
        if (address == null || store.getToken() == null || now - lastSearch < SEARCH_EVERY) {
            return false;
        }
        lastSearch = now;

        URI known = URI.create(address);
        String found = Discovery.find(
                store.getToken(), known.getHost(), known.getPort());
        if (found == null || found.equals(address)) {
            return false;
        }
        store.setAddress(found);
        return true;
    }

    Reply call(String method, String path, String body) throws IOException {
        return call(method, path, body, READ_TIMEOUT);
    }

    byte[] getImage(String path) throws IOException {
        Reply reply = call("GET", path, null, IMAGE_TIMEOUT);
        if (!reply.ok() || reply.body.length == 0) {
            throw new IOException(path + ": " + reply.status);
        }
        return reply.body;
    }

    private Reply call(String method, String path, String body, int timeout)
            throws IOException {
        try {
            Reply reply = send(store.getAddress(), method, path, body, timeout);
            if (reply.status == 401) {
                store.setSessionValid(false);
            }
            return reply;
        } catch (UnreachableException e) {
            reachable = false;
            online = false;
            throw e;
        }
    }

    JSONObject getJson(String path) throws IOException, JSONException {
        Reply reply = call("GET", path, null);
        if (!reply.ok()) {
            throw new IOException(path + ": " + reply.status);
        }
        return reply.toJson();
    }

    // Devolve null quando correu bem, ou a mensagem a mostrar
    String connect(String typedAddress, String password) {

        String address = normalize(typedAddress);
        if (address == null) {
            return "Escreve o endereço que aparece no computador, por exemplo"
                    + " 192.168.1.10.";
        }

        try {
            if (!isHomeAddress(address)) {
                return "Esse endereço não é da rede de casa.";
            }

            Reply reply = send(address, "POST", "/api/access/login",
                    new JSONObject().put("password", password).toString(),
                    READ_TIMEOUT);

            if (!reply.ok()) {
                return reply.toJson().optString("message",
                        "O computador não aceitou a ligação.");
            }
        } catch (UnreachableException e) {
            return "O computador não respondeu. Confirma que o MangaHub está"
                    + " aberto e que o telemóvel está no Wi-Fi de casa.";
        } catch (IOException | JSONException e) {
            return "Esse endereço não parece ser do MangaHub.";
        }

        probe();
        return null;
    }

    static String normalize(String typed) {
        String text = typed.trim();
        if (!text.contains("://")) {
            text = "http://" + text;
        }
        try {
            URI uri = URI.create(text);
            if (!"http".equals(uri.getScheme()) || uri.getHost() == null) {
                return null;
            }
            int port = uri.getPort() == -1 ? DEFAULT_PORT : uri.getPort();
            return "http://" + uri.getHost() + ":" + port;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // A ligação não é cifrada, por isso a palavra-passe nunca sai de casa
    private static boolean isHomeAddress(String address) throws IOException {
        try {
            InetAddress host = InetAddress.getByName(URI.create(address).getHost());
            return isHomeAddress(host);
        } catch (IOException e) {
            throw new UnreachableException(e);
        }
    }

    static boolean isHomeAddress(InetAddress host) {
        return host.isSiteLocalAddress() || host.isLinkLocalAddress();
    }

    private Reply send(String address, String method, String path,
            String body, int readTimeout) throws IOException {

        HttpURLConnection connection =
                (HttpURLConnection) new URL(address + path).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(CONNECT_TIMEOUT);
        connection.setReadTimeout(readTimeout);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        if (store.getToken() != null) {
            connection.setRequestProperty("Cookie", COOKIE + "=" + store.getToken());
        }
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
        }

        try {
            connection.connect();
        } catch (IOException e) {
            throw new UnreachableException(e);
        }

        // Um erro a partir daqui não quer dizer que o computador se desligou
        boolean finished = false;
        try {
            if (body != null) {
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }

            int status = connection.getResponseCode();
            InputStream input = status >= 400
                    ? connection.getErrorStream() : connection.getInputStream();
            byte[] bytes = input == null ? new byte[0] : readAll(input);

            if (path.equals("/api/access/login") && status < 300) {
                saveSession(address, connection);
            }

            finished = true;
            String type = connection.getContentType();
            return new Reply(status,
                    type == null ? "application/json" : type.split(";")[0], bytes);

        } finally {
            // Sem efeito se a resposta foi lida até ao fim
            if (!finished) {
                connection.disconnect();
            }
        }
    }

    private void saveSession(String address, HttpURLConnection connection) {
        String header = connection.getHeaderField("Set-Cookie");
        if (header != null && header.startsWith(COOKIE + "=")) {
            store.setConnection(address,
                    header.substring(COOKIE.length() + 1).split(";")[0]);
        }
    }

    static byte[] readAll(InputStream input) throws IOException {
        try (InputStream source = input) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[16 * 1024];
            int count;
            while ((count = source.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }
}
