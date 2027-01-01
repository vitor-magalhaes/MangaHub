package mangahub_backend.Process;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

// Liga o Suwayomi com o MangaHub e fecha-o no fim.
// Um Suwayomi que já estivesse aberto é usado, mas nunca é fechado.
@Component
public class SuwayomiProcess {

    public enum State { READY, STARTING, OFFLINE }

    private static final Logger log =
            LoggerFactory.getLogger(SuwayomiProcess.class);

    private static final int STOP_TIMEOUT_SECONDS = 15;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .build();

    private final URI graphqlUri;
    private final boolean autostart;
    private final Path home;
    private final List<String> jvmArgs;

    private Process process;
    private Path launcherDir;

    public SuwayomiProcess(
            @Value("${suwayomi.base-url}") String baseUrl,
            @Value("${suwayomi.autostart}") boolean autostart,
            @Value("${suwayomi.home}") String home,
            @Value("${suwayomi.jvm-args}") List<String> jvmArgs) {

        this.graphqlUri = URI.create(baseUrl + "/api/graphql");
        this.autostart = autostart;
        this.home = Path.of(home);
        this.jvmArgs = jvmArgs;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void startWithApplication() {
        if (autostart) {
            start();
        }
    }

    public synchronized void start() {

        if (isStarted() || isReachable()) {
            return;
        }

        Path java = home.resolve("jre/bin/javaw.exe");
        Path jar = home.resolve("bin/Suwayomi-Server.jar");

        if (!Files.exists(java) || !Files.exists(jar)) {
            log.warn("Suwayomi não encontrado em {}", home);
            return;
        }

        try {
            launcherDir = extractLauncher();

            List<String> command = new ArrayList<>();
            command.add(java.toString());
            command.add("--add-exports=java.desktop/sun.awt=ALL-UNNAMED");
            // Sem palavra-passe, o Suwayomi só deve responder a este computador
            command.add("-Dsuwayomi.tachidesk.config.server.ip=127.0.0.1");
            command.addAll(jvmArgs);
            command.add("-cp");
            command.add(launcherDir + File.pathSeparator + jar);
            command.add(SuwayomiLauncher.class.getName());

            // O Suwayomi já guarda os seus próprios registos
            process = new ProcessBuilder(command)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();

            log.info("Suwayomi ligado (processo {})", process.pid());

        } catch (IOException e) {
            log.error("Não foi possível ligar o Suwayomi", e);
        }
    }

    public State getState() {
        if (isReachable()) {
            return State.READY;
        }
        return isStarted() ? State.STARTING : State.OFFLINE;
    }

    @PreDestroy
    public synchronized void stop() {

        if (!isStarted()) {
            return;
        }

        try {
            // Ao fechar a ligação, o SuwayomiLauncher termina o processo
            process.getOutputStream().close();

            if (process.waitFor(STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                log.info("Suwayomi desligado");
                deleteLauncher();
            } else {
                // Não se força o fecho, para não estragar a base de dados
                log.warn("O Suwayomi ainda está a terminar");
            }
        } catch (IOException e) {
            log.warn("Erro ao desligar o Suwayomi", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private synchronized boolean isStarted() {
        return process != null && process.isAlive();
    }

    private boolean isReachable() {
        HttpRequest request = HttpRequest.newBuilder(graphqlUri)
                .timeout(Duration.ofSeconds(3))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"query\":\"{ __typename }\"}"))
                .build();

        try {
            return http.send(request, HttpResponse.BodyHandlers.discarding())
                    .statusCode() == 200;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    // O Suwayomi não consegue ler classes de dentro do nosso jar
    private static Path extractLauncher() throws IOException {

        Path dir = Files.createTempDirectory("mangahub-suwayomi");

        for (Class<?> type : List.of(SuwayomiLauncher.class, StdinWatcher.class)) {
            String name = type.getName().replace('.', '/') + ".class";
            Path target = dir.resolve(name);
            Files.createDirectories(target.getParent());

            try (InputStream in = type.getClassLoader().getResourceAsStream(name)) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        }

        return dir;
    }

    private void deleteLauncher() throws IOException {
        try (var files = Files.walk(launcherDir)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(file);
            }
        }
    }
}
