package mangahub_backend.Security;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

// Responde quando a app Android pergunta à rede de casa onde está o MangaHub,
// para continuar a funcionar se o router mudar o endereço do computador.
//
// Pergunta: "MANGAHUB? <código ao acaso>"
// Resposta: "MANGAHUB! <porta> <prova,prova,...>"
// Cada prova só pode ser feita por quem conhece uma sessão iniciada aqui.
// Assim a app não entrega a sessão a outro aparelho que se faça passar por nós.
@Component
public class HomeDiscovery {

    private static final Logger log = LoggerFactory.getLogger(HomeDiscovery.class);
    private static final Pattern QUESTION =
            Pattern.compile("MANGAHUB\\? ([0-9a-f]{32})");

    private final PhoneAccess phoneAccess;
    private final boolean enabled;
    private final int port;
    private DatagramSocket socket;

    public HomeDiscovery(
            PhoneAccess phoneAccess,
            @Value("${mangahub.discovery}") boolean enabled,
            @Value("${server.port}") int port) {

        this.phoneAccess = phoneAccess;
        this.enabled = enabled;
        this.port = port;
    }

    @EventListener(ApplicationReadyEvent.class)
    public synchronized void start() {
        if (!enabled) {
            return;
        }
        try {
            socket = new DatagramSocket(port);
            Thread.ofPlatform().daemon().name("descoberta").start(this::listen);
        } catch (IOException e) {
            log.warn("A app Android não vai conseguir procurar este computador", e);
        }
    }

    @PreDestroy
    public synchronized void stop() {
        if (socket != null) {
            socket.close();
        }
    }

    private void listen() {
        byte[] buffer = new byte[256];
        while (!socket.isClosed()) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);

                String answer = answer(new String(packet.getData(), 0,
                        packet.getLength(), StandardCharsets.US_ASCII));

                if (answer != null && HomeAccessFilter.isHomeAddress(packet.getAddress())) {
                    byte[] bytes = answer.getBytes(StandardCharsets.US_ASCII);
                    socket.send(new DatagramPacket(
                            bytes, bytes.length, packet.getSocketAddress()));
                }
            } catch (IOException e) {
                if (!socket.isClosed()) {
                    log.debug("Pergunta ignorada", e);
                }
            }
        }
    }

    // Devolve null quando não há nada a responder
    String answer(String question) {
        Matcher matcher = QUESTION.matcher(question);
        return matcher.matches() && phoneAccess.isEnabled()
                ? "MANGAHUB! " + port + " "
                        + String.join(",", phoneAccess.proveSessions(matcher.group(1)))
                : null;
    }
}
