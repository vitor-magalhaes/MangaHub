package mangahub_backend.Controller;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import mangahub_backend.Dto.AccessStatus;
import mangahub_backend.Dto.ApiError;
import mangahub_backend.Dto.PasswordRequest;
import mangahub_backend.Security.HomeAccessFilter;
import mangahub_backend.Security.PhoneAccess;

@RestController
@RequestMapping("/api/access")
public class AccessController {

    private final PhoneAccess phoneAccess;
    private final HomeAccessFilter filter;

    public AccessController(PhoneAccess phoneAccess, HomeAccessFilter filter) {
        this.phoneAccess = phoneAccess;
        this.filter = filter;
    }

    @GetMapping
    public AccessStatus getStatus(HttpServletRequest request) {
        boolean local = HomeAccessFilter.isLocal(request);
        return new AccessStatus(local, phoneAccess.isEnabled(),
                local || filter.hasSession(request));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody PasswordRequest request) {

        String token;
        try {
            token = phoneAccess.login(request.password());
        } catch (PhoneAccess.TooManyAttemptsException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(
                    new ApiError("Demasiadas tentativas. Espera um minuto."));
        }

        if (token == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiError("Palavra-passe errada."));
        }

        // Sem "secure" porque em casa a ligação é por http
        ResponseCookie cookie = ResponseCookie
                .from(HomeAccessFilter.SESSION_COOKIE, token)
                .httpOnly(true)
                .sameSite("Strict")
                .path("/")
                .maxAge(Duration.ofDays(180))
                .build();

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .build();
    }
}
