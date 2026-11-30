package app.powerzone.common;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static long currentUserId() {
        Jwt jwt = jwt();
        return Long.parseLong(jwt.getSubject());
    }

    public static long currentGymId() {
        return TenantContext.requireGymId();
    }

    public static boolean isStaff() {
        Jwt jwt = jwt();
        return hasAnyRole(jwt, "ADMIN", "TRAINER", "SUPER_ADMIN");
    }

    public static boolean isAdmin() {
        Jwt jwt = jwt();
        return hasAnyRole(jwt, "ADMIN", "SUPER_ADMIN");
    }

    public static Jwt jwt() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jat) {
            return jat.getToken();
        }
        throw ApiException.unauthorized("UNAUTHENTICATED", "No autenticado.");
    }

    private static boolean hasAnyRole(Jwt jwt, String... roles) {
        var claim = jwt.getClaimAsStringList("roles");
        if (claim == null) return false;
        for (String r : roles) if (claim.contains(r)) return true;
        return false;
    }
}
