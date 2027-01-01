package pt.mangahub.app;

import static org.junit.Assert.assertEquals;

import java.net.InetAddress;
import java.util.List;

import org.junit.Test;

public class DiscoveryTest {

    private static final String CHALLENGE = "0123456789abcdef0123456789abcdef";

    @Test
    public void onlyTheComputerThatKnowsTheSessionIsTrusted() {
        String proof = Discovery.prove("chave", CHALLENGE);

        assertEquals(8081, Discovery.readAnswer(
                "MANGAHUB! 8081 abc," + proof, "chave", CHALLENGE));
        assertEquals(-1, Discovery.readAnswer(
                "MANGAHUB! 8081 " + proof, "outra", CHALLENGE));
        assertEquals(-1, Discovery.readAnswer("MANGAHUB! 8081 ", "chave", CHALLENGE));
        assertEquals(-1, Discovery.readAnswer("outra coisa", "chave", CHALLENGE));
    }

    @Test
    public void searchesTheNetworkWhereTheComputerWasLastSeen() throws Exception {
        List<InetAddress> neighbours = Discovery.neighbours("192.168.0.177");

        assertEquals(254, neighbours.size());
        assertEquals("192.168.0.1", neighbours.get(0).getHostAddress());
        assertEquals(List.of(), Discovery.neighbours(null));
        assertEquals(List.of(), Discovery.neighbours("computador.local"));
    }

    @Test
    public void withoutASessionAnyMangaHubIsSuggested() {
        assertEquals(8081, Discovery.readAnswer("MANGAHUB! 8081 ", null, CHALLENGE));
    }
}
