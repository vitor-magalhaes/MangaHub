package mangahub_backend.Process;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

// Usado pela janela do MangaHub, que abre e fecha o backend
@Component
@ConditionalOnProperty("mangahub.exit-with-parent")
public class ExitWithParent {

    @EventListener(ApplicationReadyEvent.class)
    public void watchParent() {
        StdinWatcher.exitWhenClosed();
    }
}
