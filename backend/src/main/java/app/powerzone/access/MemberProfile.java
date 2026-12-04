package app.powerzone.access;

/** Datos minimos del miembro para mostrar en la tablet de recepcion. */
public record MemberProfile(
        long id,
        String firstName,
        String lastName,
        String email,
        String roleCode) {

    public String fullName() {
        String name = ((firstName == null ? "" : firstName) + " "
                + (lastName == null ? "" : lastName)).trim();
        return name.isEmpty() ? email : name;
    }

    public boolean staff() {
        return "ADMIN".equals(roleCode)
                || "TRAINER".equals(roleCode)
                || "SUPER_ADMIN".equals(roleCode);
    }
}
