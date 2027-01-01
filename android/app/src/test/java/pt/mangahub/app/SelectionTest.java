package pt.mangahub.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

public class SelectionTest {

    @Test
    public void stopsAtTheFirstChapterThatDoesNotFit() {
        Map<Integer, Long> sizes = Map.of(1, 40L, 2, 40L, 3, 40L, 4, 10L);

        assertEquals(Set.of(1, 2),
                Selection.choose(List.of(1, 2, 3, 4), sizes, 100));
    }

    @Test
    public void unknownSizesUseTheAverage() {
        Map<Integer, Long> sizes = Map.of(1, 20L, 2, 40L);

        assertEquals(Set.of(1, 2, 3),
                Selection.choose(List.of(1, 2, 3, 4), sizes, 100));
    }

    @Test
    public void addressIsCompletedAndChecked() {
        assertEquals("http://192.168.1.10:8081", Pc.normalize(" 192.168.1.10 "));
        assertEquals("http://192.168.1.10:9000", Pc.normalize("http://192.168.1.10:9000/#/x"));
        assertNull(Pc.normalize("https://exemplo.pt"));
        assertNull(Pc.normalize("não é um endereço"));
    }
}
