package mangahub_backend.Security;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Properties;

import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// Palavra-passe e sessões do telemóvel. No disco só ficam resumos (hashes).
@Component
public class PhoneAccess {

    public static class TooManyAttemptsException extends RuntimeException {
    }

    private static final int ITERATIONS = 210_000;
    private static final int MAX_SESSIONS = 10;
    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_TIME = Duration.ofMinutes(1);

    private final Path file;
    private final SecureRandom random = new SecureRandom();

    private String salt;
    private String passwordHash;
    private List<String> sessions = new ArrayList<>();

    private int failures;
    private Instant lockedUntil = Instant.MIN;

    public PhoneAccess(@Value("${mangahub.data-dir}") String dataDir)
            throws IOException {

        this.file = Path.of(dataDir, "telemovel.properties");
        load();
    }

    public synchronized boolean isEnabled() {
        return passwordHash != null;
    }

    // Mudar a palavra-passe termina todas as sessões abertas
    public synchronized void setPassword(String password) {
        salt = randomText();
        passwordHash = hashPassword(password, salt);
        sessions = new ArrayList<>();
        failures = 0;
        lockedUntil = Instant.MIN;
        save();
    }

    public synchronized void disable() {
        salt = null;
        passwordHash = null;
        sessions = new ArrayList<>();
        save();
    }

    // Devolve a chave da nova sessão, ou null se a palavra-passe estiver errada
    public synchronized String login(String password) {

        if (Instant.now().isBefore(lockedUntil)) {
            throw new TooManyAttemptsException();
        }

        if (!isEnabled() || !matches(hashPassword(password, salt), passwordHash)) {
            failures++;
            if (failures >= MAX_FAILURES) {
                failures = 0;
                lockedUntil = Instant.now().plus(LOCK_TIME);
            }
            return null;
        }

        failures = 0;
        String token = randomText();
        sessions.add(hashToken(token));
        if (sessions.size() > MAX_SESSIONS) {
            sessions.removeFirst();
        }
        save();
        return token;
    }

    public synchronized boolean isValidSession(String token) {
        if (!isEnabled() || token == null) {
            return false;
        }
        String hash = hashToken(token);
        return sessions.stream().anyMatch(session -> matches(session, hash));
    }

    // A app faz a mesma conta com a sua chave para saber que somos nós
    public synchronized List<String> proveSessions(String challenge) {
        return sessions.stream().map(session -> prove(session, challenge)).toList();
    }

    private static String prove(String session, String challenge) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    session.getBytes(StandardCharsets.US_ASCII), "HmacSHA256"));
            return HexFormat.of().formatHex(
                    mac.doFinal(challenge.getBytes(StandardCharsets.US_ASCII)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private void load() throws IOException {
        if (!Files.exists(file)) {
            return;
        }

        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        }

        salt = properties.getProperty("salt");
        passwordHash = properties.getProperty("password");
        String saved = properties.getProperty("sessions", "");
        if (!saved.isEmpty()) {
            sessions = new ArrayList<>(List.of(saved.split(",")));
        }
    }

    private void save() {
        Properties properties = new Properties();
        if (isEnabled()) {
            properties.setProperty("salt", salt);
            properties.setProperty("password", passwordHash);
            properties.setProperty("sessions", String.join(",", sessions));
        }

        try {
            // Escreve ao lado e troca, para nunca deixar o ficheiro a meio
            Files.createDirectories(file.getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary)) {
                properties.store(writer, null);
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Erro ao guardar o acesso", e);
        }
    }

    private String randomText() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean matches(String first, String second) {
        return MessageDigest.isEqual(
                first.getBytes(StandardCharsets.UTF_8),
                second.getBytes(StandardCharsets.UTF_8));
    }

    private static String hashPassword(String password, String salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(),
                    salt.getBytes(StandardCharsets.UTF_8), ITERATIONS, 256);
            return HexFormat.of().formatHex(
                    SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                            .generateSecret(spec).getEncoded());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String hashToken(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
