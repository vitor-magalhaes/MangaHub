package mangahub_backend.Controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import mangahub_backend.Dto.UpdateStatus;
import mangahub_backend.Dto.UpdatedManga;
import mangahub_backend.Service.UpdateService;

@RestController
@RequestMapping("/api/updates")
public class UpdateController {

    private final UpdateService updateService;

    public UpdateController(UpdateService updateService) {
        this.updateService = updateService;
    }

    @GetMapping
    public List<UpdatedManga> getUpdates() {
        return updateService.getUpdates();
    }

    // Procura capítulos novos; o trabalho continua em segundo plano
    @PostMapping("/check")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void checkForUpdates() {
        updateService.checkForUpdates();
    }

    @GetMapping("/status")
    public UpdateStatus getStatus() {
        return updateService.getStatus();
    }
}
