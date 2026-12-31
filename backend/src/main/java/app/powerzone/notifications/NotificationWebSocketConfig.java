package app.powerzone.notifications;

import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

@Configuration
@EnableWebSocket
public class NotificationWebSocketConfig implements WebSocketConfigurer {

    private final NotificationWebSocketHandler handler;
    private final JwtDecoder jwtDecoder;
    private final String allowedOrigins;

    public NotificationWebSocketConfig(NotificationWebSocketHandler handler,
                                       JwtDecoder jwtDecoder,
                                       @Value("${powerzone.cors-origins:http://localhost:4200}") String allowedOrigins) {
        this.handler = handler;
        this.jwtDecoder = jwtDecoder;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws/notifications")
                .setAllowedOrigins(Arrays.stream(allowedOrigins.split(",")).map(String::trim).toArray(String[]::new))
                .addInterceptors(jwtHandshakeInterceptor());
    }

    private HandshakeInterceptor jwtHandshakeInterceptor() {
        return new HandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(org.springframework.http.server.ServerHttpRequest request,
                                           org.springframework.http.server.ServerHttpResponse response,
                                           org.springframework.web.socket.WebSocketHandler wsHandler,
                                           java.util.Map<String, Object> attributes) {
                String auth = request.getHeaders().getFirst("Authorization");
                String token = auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : null;
                if (token == null && request instanceof org.springframework.http.server.ServletServerHttpRequest servlet) {
                    token = servlet.getServletRequest().getParameter("token");
                }
                if (token == null) {
                    response.setStatusCode(HttpStatus.UNAUTHORIZED);
                    return false;
                }
                try {
                    Jwt jwt = jwtDecoder.decode(token);
                    attributes.put("PZ_USER_ID", Long.parseLong(jwt.getSubject()));
                    Object gym = jwt.getClaim("gymId");
                    if (gym == null) {
                        response.setStatusCode(HttpStatus.UNAUTHORIZED);
                        return false;
                    }
                    attributes.put("PZ_GYM_ID", Long.valueOf(gym.toString()));
                    return true;
                } catch (Exception e) {
                    response.setStatusCode(HttpStatus.UNAUTHORIZED);
                    return false;
                }
            }

            @Override
            public void afterHandshake(org.springframework.http.server.ServerHttpRequest request,
                                       org.springframework.http.server.ServerHttpResponse response,
                                       org.springframework.web.socket.WebSocketHandler wsHandler,
                                       Exception exception) {
                // nada
            }
        };
    }
}
