package app.powerzone.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Resuelve el tenant por petición. Para usuarios normales el gymId sale del JWT.
 * SUPER_ADMIN puede apuntar a otro gimnasio con la cabecera X-Gym-Id; si no la
 * envía, usa el gymId de su propio token.
 */
@Component
public class TenantFilter extends OncePerRequestFilter {

    public static final String GYM_HEADER = "X-Gym-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            resolveTenant(request);
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private void resolveTenant(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuth)) {
            return;
        }
        Jwt jwt = jwtAuth.getToken();
        Object claim = jwt.getClaim("gymId");
        long tokenGymId = claim instanceof Number number ? number.longValue() : Long.parseLong(String.valueOf(claim));
        boolean superAdmin = jwtAuth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        TenantContext.setSuperAdmin(superAdmin);

        String header = request.getHeader(GYM_HEADER);
        if (header != null && !header.isBlank()) {
            if (!superAdmin) {
                throw ApiException.forbidden("TENANT_OVERRIDE_FORBIDDEN",
                        "Solo SUPER_ADMIN puede seleccionar otro gimnasio con X-Gym-Id.");
            }
            try {
                TenantContext.setGymId(Long.parseLong(header.trim()));
            } catch (NumberFormatException ex) {
                throw ApiException.badRequest("INVALID_GYM_ID", "X-Gym-Id debe ser un identificador numérico.");
            }
            return;
        }
        TenantContext.setGymId(tokenGymId);
    }
}
