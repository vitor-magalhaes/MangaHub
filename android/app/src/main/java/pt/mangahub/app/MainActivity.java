package pt.mangahub.app;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.MimeTypeMap;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONObject;

// Mostra a interface do MangaHub, que vem dentro da app
public class MainActivity extends Activity {

    // Domínio reservado pelo Android para conteúdo local; nunca vai à rede
    private static final String HOST = "appassets.androidplatform.net";
    private static final String HOME = "https://" + HOST + "/";

    private final ExecutorService requests = Executors.newCachedThreadPool();
    // As gravações têm de chegar pela ordem em que foram feitas
    private final ExecutorService writes = Executors.newSingleThreadExecutor();
    private Server server;
    private WebView webView;

    @Override
    @SuppressLint("SetJavaScriptEnabled")
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        server = Server.get(this);
        readLink(getIntent());

        webView = new WebView(this);
        webView.setBackgroundColor(getColor(R.color.ink));
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setAllowFileAccess(false);
        webView.getSettings().setAllowContentAccess(false);
        webView.setWebViewClient(new Client());
        webView.addJavascriptInterface(new Bridge(), "MangaHubApp");

        FrameLayout layout = new FrameLayout(this);
        layout.addView(webView);
        if (Build.VERSION.SDK_INT >= 30) {
            // Não deixa a app ficar por baixo das barras e do teclado
            layout.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        setContentView(layout);
        webView.loadUrl(HOME);

        SyncJob.schedule(this);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (readLink(intent)) {
            webView.loadUrl(HOME + "#/telemovel");
            webView.reload();
        }
    }

    private boolean readLink(Intent intent) {
        Uri link = intent.getData();
        if (link == null || !link.isHierarchical()) {
            return false;
        }
        server.suggestAddress(link.getQueryParameter("endereco"));
        return true;
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (server.getSync().isRunning()) {
            SyncJob.continueNow(this);
        }
    }

    @Override
    protected void onDestroy() {
        webView.destroy();
        requests.shutdown();
        writes.shutdown();
        super.onDestroy();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private final class Client extends WebViewClient {

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri url = request.getUrl();
            if (HOST.equals(url.getHost())) {
                return false;
            }
            // As ligações externas abrem no navegador
            if ("https".equals(url.getScheme())) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, url));
                } catch (ActivityNotFoundException e) {
                    // Não há navegador instalado
                }
            }
            return true;
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(
                WebView view, WebResourceRequest request) {

            Uri url = request.getUrl();
            if (!HOST.equals(url.getHost())) {
                return toResponse(Reply.error(403, "Endereço não permitido."));
            }

            String path = url.getPath();
            if (path.startsWith("/api/") || path.startsWith("/app/")) {
                String query = url.getEncodedQuery();
                return toResponse(server.handle(request.getMethod(),
                        query == null ? path : path + "?" + query, null));
            }
            return openAsset(path.equals("/") ? "/index.html" : path);
        }

        private WebResourceResponse openAsset(String path) {
            try {
                String extension = path.substring(path.lastIndexOf('.') + 1);
                String type = switch (extension) {
                    case "js" -> "text/javascript";
                    case "json" -> "application/json";
                    case "woff2" -> "font/woff2";
                    default -> MimeTypeMap.getSingleton()
                            .getMimeTypeFromExtension(extension);
                };
                return new WebResourceResponse(
                        type, "utf-8", getAssets().open("www" + path));
            } catch (IOException e) {
                return toResponse(Reply.error(404, "Não existe."));
            }
        }

        private WebResourceResponse toResponse(Reply reply) {
            // O Android não aceita respostas sem texto de estado nem os 3xx
            int status = reply.status >= 300 && reply.status < 400 ? 502 : reply.status;
            return new WebResourceResponse(reply.type,
                    reply.type.startsWith("image/") ? null : "utf-8",
                    status, reply.ok() ? "OK" : "Erro",
                    Map.of("Cache-Control", "no-store"),
                    new ByteArrayInputStream(reply.body));
        }
    }

    // O Android não mostra o conteúdo dos pedidos PUT e POST da página, por
    // isso a interface entrega-os aqui. Só a nossa interface é carregada.
    private final class Bridge {

        @JavascriptInterface
        public void send(String id, String method, String path, String body) {
            ExecutorService executor = path.startsWith("/app/") ? requests : writes;
            executor.execute(() -> {
                Reply reply = server.handle(method, path, body);
                String script = "window.mangaHubReply(" + JSONObject.quote(id) + ","
                        + reply.status + "," + JSONObject.quote(reply.text()) + ")";
                webView.post(() -> webView.evaluateJavascript(script, null));
            });
        }
    }
}
