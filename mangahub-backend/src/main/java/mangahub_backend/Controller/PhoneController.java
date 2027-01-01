package mangahub_backend.Controller;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import mangahub_backend.Dto.PasswordRequest;
import mangahub_backend.Dto.PhoneStatus;
import mangahub_backend.Dto.PhoneSync;
import mangahub_backend.Security.PhoneAccess;
import mangahub_backend.Service.OfflineService;

// Só acessível no computador (ver HomeAccessFilter)
@RestController
@RequestMapping("/api/phone")
public class PhoneController {

    private final PhoneAccess phoneAccess;
    private final OfflineService offlineService;
    private final int port;

    public PhoneController(
            PhoneAccess phoneAccess,
            OfflineService offlineService,
            @Value("${server.port}") int port) {

        this.phoneAccess = phoneAccess;
        this.offlineService = offlineService;
        this.port = port;
    }

    @GetMapping
    public PhoneStatus getStatus() {
        return new PhoneStatus(phoneAccess.isEnabled(), findUrl());
    }

    // Última vez que a app Android guardou capítulos
    @GetMapping("/sync")
    public PhoneSync getLastSync() {
        return offlineService.getLastSync();
    }

    @PutMapping("/password")
    public PhoneStatus setPassword(@Valid @RequestBody PasswordRequest request) {
        phoneAccess.setPassword(request.password());
        return getStatus();
    }

    @DeleteMapping
    public PhoneStatus disable() {
        phoneAccess.disable();
        return getStatus();
    }

    // Pergunta ao sistema que endereço usaria para sair para a rede.
    // Com UDP, connect não envia nada; só escolhe a placa de rede certa.
    private String findUrl() {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(new InetSocketAddress("192.0.2.1", 9));
            InetAddress address = socket.getLocalAddress();
            return address.isSiteLocalAddress()
                    ? "http://" + address.getHostAddress() + ":" + port
                    : null;
        } catch (IOException e) {
            return null;
        }
    }
}
