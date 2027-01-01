package mangahub_backend.Controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import mangahub_backend.Dto.SuwayomiStatus;
import mangahub_backend.Process.SuwayomiProcess;

@RestController
@RequestMapping("/api/suwayomi")
public class SuwayomiController {

    private final SuwayomiProcess suwayomi;

    public SuwayomiController(SuwayomiProcess suwayomi) {
        this.suwayomi = suwayomi;
    }

    @GetMapping("/status")
    public SuwayomiStatus getStatus() {
        return new SuwayomiStatus(suwayomi.getState());
    }

    @PostMapping("/start")
    public SuwayomiStatus start() {
        suwayomi.start();
        return getStatus();
    }
}
