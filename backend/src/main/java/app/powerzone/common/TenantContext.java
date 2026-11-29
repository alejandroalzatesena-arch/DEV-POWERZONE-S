package app.powerzone.common;

/**
 * Contexto de tenant resuelto por petición. El gymId se establece desde el JWT
 * y, para SUPER_ADMIN, puede sobreescribirse con X-Gym-Id.
 */
public final class TenantContext {

    private static final ThreadLocal<Long> GYM_ID = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> SUPER_ADMIN = ThreadLocal.withInitial(() -> false);

    private TenantContext() {
    }

    public static void setGymId(Long gymId) {
        if (gymId == null) {
            GYM_ID.remove();
        } else {
            GYM_ID.set(gymId);
        }
    }

    public static Long getGymId() {
        return GYM_ID.get();
    }

    public static long requireGymId() {
        Long gymId = GYM_ID.get();
        if (gymId == null) {
            throw ApiException.forbidden("TENANT_REQUIRED", "No se pudo resolver el gimnasio de la solicitud.");
        }
        return gymId;
    }

    public static void setSuperAdmin(boolean superAdmin) {
        SUPER_ADMIN.set(superAdmin);
    }

    public static boolean isSuperAdmin() {
        return Boolean.TRUE.equals(SUPER_ADMIN.get());
    }

    public static void clear() {
        GYM_ID.remove();
        SUPER_ADMIN.remove();
    }
}
