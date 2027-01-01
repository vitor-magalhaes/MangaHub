package pt.mangahub.app;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Escolhe os capítulos que cabem no espaço dado pelo utilizador
final class Selection {

    private static final long DEFAULT_SIZE = 6L * 1024 * 1024;

    private Selection() {
    }

    // wanted vem por ordem de importância. Para no primeiro que não cabe, em
    // vez de procurar um mais pequeno, para a escolha ser sempre a mesma.
    static Set<Integer> choose(
            List<Integer> wanted, Map<Integer, Long> sizes, long limit) {

        long average = average(sizes);
        long used = 0;
        Set<Integer> chosen = new LinkedHashSet<>();

        for (int id : wanted) {
            Long size = sizes.get(id);
            used += size == null ? average : size;
            if (used > limit) {
                break;
            }
            chosen.add(id);
        }
        return chosen;
    }

    static long average(Map<Integer, Long> sizes) {
        if (sizes.isEmpty()) {
            return DEFAULT_SIZE;
        }
        long total = 0;
        for (long size : sizes.values()) {
            total += size;
        }
        return total / sizes.size();
    }
}
