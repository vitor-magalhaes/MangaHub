package mangahub_backend.Process;

import java.io.IOException;

// Termina o programa de forma limpa quando quem o abriu fecha a ligação.
// No Windows não há outra forma simples de pedir a um processo para sair.
final class StdinWatcher {

    private StdinWatcher() {
    }

    static void exitWhenClosed() {
        Thread watcher = new Thread(() -> {
            try {
                while (System.in.read() != -1) {
                    // Ignora o que for escrito; só interessa o fim
                }
            } catch (IOException e) {
                // Uma ligação partida também significa que deve sair
            }
            System.exit(0);
        }, "stdin-watcher");

        watcher.setDaemon(true);
        watcher.start();
    }
}
