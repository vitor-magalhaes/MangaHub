package mangahub_backend.Security;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Objects;
import java.util.Set;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import mangahub_backend.Dto.ApiError;
import tools.jackson.databind.ObjectMapper;

// O computador entra sem palavra-passe. Os outros aparelhos têm de estar na
// rede de casa e iniciar sessão.
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class HomeAccessFilter extends OncePerRequestFilter {

    public static final String SESSION_COOKIE = "mangahub_session";

    // Um site malicioso pode apontar o seu domínio para 127.0.0.1, por isso
    // não chega o pedido vir do próprio computador
    private static final Set<String> LOCAL_HOSTS =
            Set.of("localhost", "127.0.0.1", "[::1]");

    private final PhoneAccess phoneAccess;
    private final ObjectMapper objectMapper;

    public HomeAccessFilter(PhoneAccess phoneAccess, ObjectMapper objectMapper) {
        this.phoneAccess = phoneAccess;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        // Outro site aberto no navegador não pode dar ordens ao MangaHub
        if (isFromAnotherSite(request)) {
            reject(response, HttpStatus.FORBIDDEN, "Pedido de outro site.");
            return;
        }

        if (isLocal(request)) {
            chain.doFilter(request, response);
            return;
        }

        if (!isHomeNetwork(request)) {
            reject(response, HttpStatus.FORBIDDEN,
                    "O MangaHub só está disponível na rede de casa.");
            return;
        }

        // O servidor já descodificou e normalizou estas duas partes; o
        // endereço original permitiria disfarçar "/api" com %61pi
        String path = request.getServletPath()
                + Objects.requireNonNullElse(request.getPathInfo(), "");

        // As páginas não têm dados; o início de sessão tem de ser acessível
        if (!path.startsWith("/api/") || path.equals("/api/access")
                || path.equals("/api/access/login")) {
            chain.doFilter(request, response);
            return;
        }

        if (!hasSession(request)) {
            reject(response, HttpStatus.UNAUTHORIZED, "Inicia sessão para continuar.");
            return;
        }

        // A palavra-passe só se muda no computador, e as cópias só lá se repõem
        if (path.startsWith("/api/phone") || (path.startsWith("/api/backups")
                && !request.getMethod().equals("GET"))) {
            reject(response, HttpStatus.FORBIDDEN, "Só disponível no computador.");
            return;
        }

        chain.doFilter(request, response);
    }

    public static boolean isLocal(HttpServletRequest request) {
        return address(request).isLoopbackAddress()
                && LOCAL_HOSTS.contains(request.getServerName());
    }

    // O navegador indica sempre a origem em pedidos que não sejam GET
    private static boolean isFromAnotherSite(HttpServletRequest request) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null || request.getMethod().equals("GET")
                || request.getMethod().equals("HEAD")) {
            return false;
        }
        try {
            return !request.getServerName().equalsIgnoreCase(URI.create(origin).getHost());
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    public boolean hasSession(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, SESSION_COOKIE);
        return cookie != null && phoneAccess.isValidSession(cookie.getValue());
    }

    private static boolean isHomeNetwork(HttpServletRequest request) {
        return isHomeAddress(address(request));
    }

    static boolean isHomeAddress(InetAddress address) {
        // fc00::/7 é o equivalente em IPv6 aos endereços privados
        boolean privateIpv6 = address.getAddress().length == 16
                && (address.getAddress()[0] & 0xfe) == 0xfc;
        return address.isLoopbackAddress() || address.isSiteLocalAddress()
                || address.isLinkLocalAddress() || privateIpv6;
    }

    private static InetAddress address(HttpServletRequest request) {
        try {
            // É sempre um endereço numérico, por isso não consulta o DNS
            return InetAddress.getByName(request.getRemoteAddr());
        } catch (UnknownHostException e) {
            throw new IllegalStateException(e);
        }
    }

    private void reject(HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(
                objectMapper.writeValueAsString(new ApiError(message)));
    }
}
