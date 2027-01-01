package mangahub_backend.Controller;

import java.io.IOException;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import mangahub_backend.Dto.Backup;
import mangahub_backend.Dto.BackupList;
import mangahub_backend.Service.BackupService;

// O telemóvel só pode ler as cópias (ver HomeAccessFilter)
@RestController
@RequestMapping("/api/backups")
public class BackupController {

    private final BackupService backupService;

    public BackupController(BackupService backupService) {
        this.backupService = backupService;
    }

    @GetMapping
    public BackupList list() {
        return backupService.list();
    }

    @GetMapping("/{name}")
    public ResponseEntity<Resource> download(@PathVariable String name) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(new FileSystemResource(backupService.getFile(name)));
    }

    @PostMapping
    public Backup create() {
        return backupService.create();
    }

    @PostMapping("/{name}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restore(@PathVariable String name) {
        backupService.restore(name);
    }

    // Uma cópia trazida de outro sítio, por exemplo do telemóvel
    @PostMapping("/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restoreFile(@RequestParam MultipartFile file) throws IOException {
        backupService.restore(file.getBytes());
    }
}
