package app.powerzone.common;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import javax.sql.DataSource;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

/**
 * Aplica el tenant actual a cada conexión obtenida del pool. Usa set_config
 * con is_local=false y lo limpia al cerrar la conexión, evitando fugas entre
 * peticiones cuando el pool reutiliza conexiones.
 */
@Component
public class TenantDataSourcePostProcessor implements BeanPostProcessor {

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (!(bean instanceof DataSource ds) || bean instanceof TenantDataSourceMarker) {
            return bean;
        }
        if (!"dataSource".equals(beanName)) {
            return bean;
        }
        return Proxy.newProxyInstance(DataSource.class.getClassLoader(),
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
            applyTenant(conn);
            return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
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
            try (PreparedStatement ps = conn.prepareStatement("SELECT set_config('app.current_gym_id', ?, false)")) {
                ps.setString(1, gymId == null ? "" : Long.toString(gymId));
                ps.execute();
            } catch (Exception ignored) {
                // En entornos sin la GUC configurada o durante bootstrap no bloqueamos la conexión.
            }
        }

        private void clearTenant(Connection conn) {
            try (PreparedStatement ps = conn.prepareStatement("SELECT set_config('app.current_gym_id', '', false)")) {
                ps.execute();
            } catch (Exception ignored) {
                // Evita enmascarar el cierre real.
            }
        }
    }
}
