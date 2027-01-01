package pt.mangahub.app;

import java.nio.charset.StandardCharsets;

import org.json.JSONException;
import org.json.JSONObject;

// Resposta a um pedido da interface, venha do computador ou do telemóvel
final class Reply {

    final int status;
    final String type;
    final byte[] body;

    Reply(int status, String type, byte[] body) {
        this.status = status;
        this.type = type;
        this.body = body;
    }

    static Reply json(Object json) {
        return new Reply(200, "application/json",
                json.toString().getBytes(StandardCharsets.UTF_8));
    }

    static Reply empty() {
        return new Reply(204, "application/json", new byte[0]);
    }

    static Reply error(int status, String message) {
        return new Reply(status, "application/json",
                ("{\"message\":" + JSONObject.quote(message) + "}")
                        .getBytes(StandardCharsets.UTF_8));
    }

    boolean ok() {
        return status >= 200 && status < 300;
    }

    String text() {
        return new String(body, StandardCharsets.UTF_8);
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject(text());
    }
}
