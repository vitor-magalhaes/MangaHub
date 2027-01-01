package pt.mangahub.app;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

// Pergunta à rede de casa onde está o MangaHub. O formato das mensagens está
// explicado em HomeDiscovery.java, no backend.
final class Discovery {

    private static final int ATTEMPTS = 2;
    private static final int WAIT = 800;

    private Discovery() {
    }

    // Com uma sessão iniciada, só aceita o computador que a conhece.
    // lastHost é o último endereço conhecido, ou null.
    // Devolve null quando ninguém responde.
    static String find(String token, String lastHost, int port) {
        String challenge = hex(randomBytes());
        byte[] question = ("MANGAHUB? " + challenge).getBytes(StandardCharsets.US_ASCII);

        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            socket.setSoTimeout(WAIT);
            Set<InetAddress> addresses = broadcastAddresses();
            addresses.addAll(neighbours(lastHost));
            for (int i = 0; i < ATTEMPTS; i++) {
                for (InetAddress address : addresses) {
                    try {
                        socket.send(new DatagramPacket(
                                question, question.length, address, port));
                    } catch (IOException e) {
                        // Esta rede não aceita; as outras podem aceitar
                    }
                }
                String found = receive(socket, token, challenge);
                if (found != null) {
                    return found;
                }
            }
        } catch (IOException e) {
            // Sem rede
        }
        return null;
    }

    private static String receive(DatagramSocket socket, String token, String challenge)
            throws IOException {
        byte[] buffer = new byte[2048];
        try {
            while (true) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                int port = readAnswer(new String(packet.getData(), 0,
                        packet.getLength(), StandardCharsets.US_ASCII), token, challenge);
                if (port > 0 && Pc.isHomeAddress(packet.getAddress())) {
                    return "http://" + packet.getAddress().getHostAddress() + ":" + port;
                }
            }
        } catch (SocketTimeoutException e) {
            return null;
        }
    }

    // Devolve a porta, ou -1 se a resposta não servir
    static int readAnswer(String answer, String token, String challenge) {
        String[] parts = answer.split(" ", -1);
        if (parts.length != 3 || !parts[0].equals("MANGAHUB!")
                || !parts[1].matches("\\d{1,5}")) {
            return -1;
        }
        boolean trusted = token == null
                || List.of(parts[2].split(",")).contains(prove(token, challenge));
        return trusted ? Integer.parseInt(parts[1]) : -1;
    }

    static String prove(String token, String challenge) {
        try {
            String key = hex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    key.getBytes(StandardCharsets.US_ASCII), "HmacSHA256"));
            return hex(mac.doFinal(challenge.getBytes(StandardCharsets.US_ASCII)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    // Com dois routers em casa, uma pergunta a toda a rede não passa de um para
    // o outro. Por isso pergunta também, um a um, aos endereços próximos do
    // último em que o computador esteve.
    static List<InetAddress> neighbours(String host) throws IOException {
        List<InetAddress> addresses = new ArrayList<>();
        if (host != null && host.matches("\\d+(\\.\\d+){3}")) {
            String network = host.substring(0, host.lastIndexOf('.') + 1);
            for (int last = 1; last < 255; last++) {
                addresses.add(InetAddress.getByName(network + last));
            }
        }
        return addresses;
    }

    private static Set<InetAddress> broadcastAddresses() throws IOException {
        Set<InetAddress> addresses = new LinkedHashSet<>();
        for (NetworkInterface network
                : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!network.isUp() || network.isLoopback()) {
                continue;
            }
            for (InterfaceAddress address : network.getInterfaceAddresses()) {
                if (address.getBroadcast() != null) {
                    addresses.add(address.getBroadcast());
                }
            }
        }
        return addresses;
    }

    private static byte[] randomBytes() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        return bytes;
    }

    private static String hex(byte[] bytes) {
        StringBuilder text = new StringBuilder();
        for (byte value : bytes) {
            text.append(String.format("%02x", value));
        }
        return text.toString();
    }
}
