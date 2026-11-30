package app.powerzone.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class TenantFilterTest {

    private final TenantFilter filter = new TenantFilter();

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        TenantContext.clear();
    }

    @Test
    void setsGymFromJwt() throws Exception {
        Jwt jwt = Jwt.withTokenValue("t").header("alg","none").subject("1").claim("gymId", 7).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_MEMBER"))));
        FilterChain chain = (req, res) -> assertThat(TenantContext.getGymId()).isEqualTo(7L);
        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), chain);
        assertThat(TenantContext.getGymId()).isNull();
    }

    @Test
    void superAdminCanOverrideGym() throws Exception {
        Jwt jwt = Jwt.withTokenValue("t").header("alg","none").subject("1").claim("gymId", 7).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(TenantFilter.GYM_HEADER, "99");
        FilterChain chain = (r, res) -> {
            assertThat(TenantContext.getGymId()).isEqualTo(99L);
            assertThat(TenantContext.isSuperAdmin()).isTrue();
        };
        filter.doFilter(req, new MockHttpServletResponse(), chain);
    }

    @Test
    void memberCannotOverrideGym() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg","none").subject("1").claim("gymId", 7).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_MEMBER"))));
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(TenantFilter.GYM_HEADER, "99");
        assertThatThrownBy(() -> filter.doFilter(req, new MockHttpServletResponse(), (r, res) -> {}))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("SUPER_ADMIN");
    }
}
