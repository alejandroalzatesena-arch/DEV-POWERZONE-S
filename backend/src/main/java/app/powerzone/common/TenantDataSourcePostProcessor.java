package app.powerzone.common;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

/**
 * Aplica el tenant actual a cada conexion obtenida del pool. Usa set_config
 * con is_local=false y lo limpia al cerrar la conexion, evitando fugas entre
 * peticiones cuando el pool reutiliza conexiones.
 *
 * <p>Si la peticion tiene un gimnasio resuelto y no se puede fijar
 * {@code app.current_gym_id}, la peticion falla: continuar con la GUC vacia
 * dejaria las politicas RLS en modo permisivo (fail-open).</p>
 */
@Component
public class TenantDataSourcePostProcessor implements BeanPostProcessor {

    private static final Logger log = LoggerFactory.getLogger(TenantDataSourcePostProcessor.class);

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (!(bean instanceof DataSource ds) || bean instanceof TenantDataSourceMarker) {
            return bean;
        }
        if (!"dataSource".equals(beanName)) {
            return bean;
        }
        return Proxy.newProxyInstance(TenantDataSourcePostProcessor.class.getClassLoader(),
                new Class<?>[] {DataSource.class, TenantDataSourceMarker.class},
                new TenantDataSourceHandler(ds));
    }

    interface TenantDataSourceMarker {
    }

    private record TenantDataSourceHandler(DataSource delegate) implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if ("unwrap".equals(method.getName()) && args != null && args.length == 1) {
                Class<?> iface = (Class<?>) args[0];
                if (iface.isInstance(delegate)) return delegate;
            }
            if ("isWrapperFor".equals(method.getName()) && args != null && args.length == 1) {
                Class<?> iface = (Class<?>) args[0];
                if (iface.isInstance(delegate)) return true;
            }
            Object result = method.invoke(delegate, args);
            if (result instanceof Connection conn && "getConnection".equals(method.getName())) {
                return wrapConnection(conn);
            }
            return result;
        }

        private Connection wrapConnection(Connection conn) {
            try {
                applyTenant(conn);
            } catch (RuntimeException ex) {
                closeQuietly(conn);
                throw ex;
            }
            return (Connection) Proxy.newProxyInstance(TenantDataSourcePostProcessor.class.getClassLoader(),
                    new Class<?>[] {Connection.class},
                    (p, m, a) -> {
                        if ("close".equals(m.getName())) {
                            clearTenant(conn);
                            return m.invoke(conn, a);
                        }
                        return m.invoke(conn, a);
                    });
        }

        private void applyTenant(Connection conn) {
            Long gymId = TenantContext.getGymId();
            String value = gymId == null ? "" : Long.toString(gymId);
            try (PreparedStatement ps = conn.prepareStatement("SELECT set_config('app.current_gym_id', ?, false)")) {
                ps.setString(1, value);
                ps.execute();
            } catch (SQLException ex) {
                if (gymId != null) {
                    throw new IllegalStateException(
                            "No se pudo aplicar el gimnasio " + gymId + " a la conexion de base de datos.", ex);
                }
                // Bootstrap, login y webhooks no tienen tenant: la GUC vacia es el modo esperado.
                log.warn("No se pudo limpiar app.current_gym_id en una conexion sin tenant: {}", ex.getMessage());
            }
        }

        private void clearTenant(Connection conn) {
            try (PreparedStatement ps = conn.prepareStatement("SELECT set_config('app.current_gym_id', '', false)")) {
                ps.execute();
            } catch (SQLException ex) {
                // No se enmascara el cierre real, pero una GUC sin limpiar es un riesgo de fuga.
                log.error("No se pudo limpiar app.current_gym_id al cerrar la conexion: {}", ex.getMessage(), ex);
            }
        }

        private void closeQuietly(Connection conn) {
            try {
                conn.close();
            } catch (SQLException ex) {
                log.debug("No se pudo cerrar la conexion tras fallar el set del tenant", ex);
            }
        }
    }
}
