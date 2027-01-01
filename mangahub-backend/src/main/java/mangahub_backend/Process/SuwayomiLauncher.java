package mangahub_backend.Process;

// Corre dentro do processo do Suwayomi: arranca-o e fecha-o quando o
// MangaHub termina. Só pode usar classes do Java e o StdinWatcher.
public final class SuwayomiLauncher {

    private static final String MAIN_CLASS = "suwayomi.tachidesk.MainKt";

    private SuwayomiLauncher() {
    }

    public static void main(String[] args) throws Exception {
        StdinWatcher.exitWhenClosed();

        Class.forName(MAIN_CLASS)
                .getMethod("main", String[].class)
                .invoke(null, (Object) args);
    }
}
