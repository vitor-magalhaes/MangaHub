package mangahub_backend.Controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import mangahub_backend.Dto.OfflinePlan;
import mangahub_backend.Dto.PhoneReport;
import mangahub_backend.Service.OfflineService;

// Usado pela app Android para guardar capítulos
@RestController
@RequestMapping("/api/offline")
public class OfflineController {

    private final OfflineService offlineService;

    public OfflineController(OfflineService offlineService) {
        this.offlineService = offlineService;
    }

    @GetMapping("/plan")
    public OfflinePlan getPlan() {
        return offlineService.getPlan();
    }

    @PostMapping("/report")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void report(@Valid @RequestBody PhoneReport report) {
        offlineService.report(report);
    }
}
