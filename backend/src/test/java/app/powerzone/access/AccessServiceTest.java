package app.powerzone.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.powerzone.access.dto.AccessDecision;
import app.powerzone.access.dto.QrResponse;
import app.powerzone.access.dto.ValidateAccessRequest;
import app.powerzone.billing.Membership;
import app.powerzone.billing.MembershipRepository;
import app.powerzone.common.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccessServiceTest {

    private static final String SECRET = "powerzone-access-test-secret-32-bytes";
    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");
    private static final long GYM = 1L;
    private static final long USER = 7L;
    private static final long CREDENTIAL = 42L;
    private static final long DEVICE = 5L;

    @Mock
    private AccessCredentialRepository credentialRepository;
    @Mock
    private AccessDeviceRepository deviceRepository;
    @Mock
    private AccessAttemptRepository attemptRepository;
    @Mock
    private AttendanceRepository attendanceRepository;
    @Mock
    private MembershipRepository membershipRepository;
    @Mock
    private MemberProfileRepository memberRepository;
    @Mock
    private AttendanceService attendanceService;

    private QrTokenService qrTokenService;
    private AccessService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        qrTokenService = new QrTokenService(SECRET, 60, clock);
        service = new AccessService(
                qrTokenService,
                credentialRepository,
                deviceRepository,
                attemptRepository,
                attendanceRepository,
                membershipRepository,
                memberRepository,
                attendanceService,
                clock);
    }

    private AccessCredential credential(boolean usable) {
        return new AccessCredential(
                CREDENTIAL, GYM, USER, usable, usable ? null : NOW.minusSeconds(3600),
                NOW.minusSeconds(86400));
    }

    private MemberProfile member(String role) {
        return new MemberProfile(USER, "Ana", "Perez", "ana@powerzone.test", role);
    }

    private Membership membership(LocalDate endsAt) {
        return new Membership(1L, GYM, USER, 2L, "Mensual",
                LocalDate.of(2026, 11, 1), endsAt, NOW);
    }

    @Test
    @DisplayName("emite un QR firmado para la credencial del miembro")
    void emiteQr() {
        when(credentialRepository.ensure(GYM, USER)).thenReturn(credential(true));

        QrResponse response = service.issueQr(USER, GYM);

        assertThat(response.credentialId()).isEqualTo(CREDENTIAL);
        assertThat(response.expiresAt()).isEqualTo(NOW.plusSeconds(60));
        QrPayload payload = qrTokenService.verify(response.token());
        assertThat(payload.userId()).isEqualTo(USER);
        assertThat(payload.gymId()).isEqualTo(GYM);
    }

    @Test
    @DisplayName("no emite QR si la credencial esta revocada")
    void noEmiteQrRevocado() {
        when(credentialRepository.ensure(GYM, USER)).thenReturn(credential(false));

        assertThatThrownBy(() -> service.issueQr(USER, GYM))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).code())
                .isEqualTo("CREDENTIAL_REVOKED");
    }

    @Test
    @DisplayName("registra la entrada en el primer escaneo")
    void registraEntrada() {
        String token = qrTokenService.generate(USER, GYM, CREDENTIAL);
        QrPayload payload = qrTokenService.verify(token);

        when(credentialRepository.findById(GYM, CREDENTIAL))
                .thenReturn(Optional.of(credential(true)));
        when(memberRepository.find(GYM, USER)).thenReturn(Optional.of(member("MEMBER")));
        when(attemptRepository.existsAllowed(GYM, payload.jti())).thenReturn(false);
        when(membershipRepository.findByUser(GYM, USER))
                .thenReturn(Optional.of(membership(LocalDate.of(2026, 12, 31))));
        when(attendanceRepository.findOpen(GYM, USER)).thenReturn(Optional.empty());
        when(attendanceService.occupancy(GYM))
                .thenReturn(new Occupancy(GYM, 5, 100, 5, "DISPONIBLE"));
        when(attendanceRepository.open(GYM, USER, null))
                .thenReturn(new AttendanceSession(11L, GYM, USER, NOW, null, null, null));

        AccessDecision decision = service.validate(
                GYM, new ValidateAccessRequest(token, null));

        assertThat(decision.allowed()).isTrue();
        assertThat(decision.reason()).isEqualTo("CHECK_IN");
        assertThat(decision.attendanceState()).isEqualTo("CHECK_IN");
        assertThat(decision.memberName()).isEqualTo("Ana Perez");
        verify(attendanceRepository).open(GYM, USER, null);
        verify(attendanceRepository).lockGym(GYM);
        verify(attemptRepository).insert(
                eq(GYM), eq(USER), isNull(), eq(CREDENTIAL), eq(payload.jti()),
                eq("QR"), eq("ALLOW"), eq("CHECK_IN"));
    }

    @Test
    @DisplayName("el segundo escaneo cierra la sesion abierta")
    void registraSalida() {
        String token = qrTokenService.generate(USER, GYM, CREDENTIAL);
        QrPayload payload = qrTokenService.verify(token);

        when(credentialRepository.findById(GYM, CREDENTIAL))
                .thenReturn(Optional.of(credential(true)));
        when(memberRepository.find(GYM, USER)).thenReturn(Optional.of(member("MEMBER")));
        when(attemptRepository.existsAllowed(GYM, payload.jti())).thenReturn(false);
        when(membershipRepository.findByUser(GYM, USER))
                .thenReturn(Optional.of(membership(LocalDate.of(2026, 12, 31))));
        when(attendanceRepository.findOpen(GYM, USER)).thenReturn(Optional.of(
                new AttendanceSession(11L, GYM, USER, NOW.minusSeconds(3600), null, null, null)));
        when(attendanceService.occupancy(GYM))
                .thenReturn(new Occupancy(GYM, 4, 100, 4, "DISPONIBLE"));

        AccessDecision decision = service.validate(
                GYM, new ValidateAccessRequest(token, null));

        assertThat(decision.allowed()).isTrue();
        assertThat(decision.reason()).isEqualTo("CHECK_OUT");
        assertThat(decision.attendanceSince()).isEqualTo(NOW.minusSeconds(3600));
        verify(attendanceRepository).close(11L, null);
        verify(attendanceRepository, never()).open(anyLong(), anyLong(), any());
    }

    @Test
    @DisplayName("deniega y audita la reutilizacion de un token")
    void deniegaReplay() {
        String token = qrTokenService.generate(USER, GYM, CREDENTIAL);
        QrPayload payload = qrTokenService.verify(token);

        when(credentialRepository.findById(GYM, CREDENTIAL))
                .thenReturn(Optional.of(credential(true)));
        when(memberRepository.find(GYM, USER)).thenReturn(Optional.of(member("MEMBER")));
        when(attemptRepository.existsAllowed(GYM, payload.jti())).thenReturn(true);
        when(membershipRepository.findByUser(GYM, USER))
                .thenReturn(Optional.of(membership(LocalDate.of(2026, 12, 31))));
        when(attendanceService.occupancy(GYM))
                .thenReturn(new Occupancy(GYM, 5, 100, 5, "DISPONIBLE"));

        AccessDecision decision = service.validate(
                GYM, new ValidateAccessRequest(token, null));

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.reason()).isEqualTo("QR_ALREADY_USED");
        verify(attendanceRepository, never()).open(anyLong(), anyLong(), any());
        verify(attendanceRepository, never()).close(anyLong(), any());
        verify(attemptRepository).insert(
                eq(GYM), eq(USER), isNull(), eq(CREDENTIAL), eq(payload.jti()),
                eq("QR"), eq("DENY"), eq("QR_ALREADY_USED"));
    }

    @Test
    @DisplayName("deniega a un miembro sin membresia vigente")
    void deniegaMembresiaInactiva() {
        String token = qrTokenService.generate(USER, GYM, CREDENTIAL);

        when(credentialRepository.findById(GYM, CREDENTIAL))
                .thenReturn(Optional.of(credential(true)));
        when(memberRepository.find(GYM, USER)).thenReturn(Optional.of(member("MEMBER")));
        when(attemptRepository.existsAllowed(eq(GYM), anyString())).thenReturn(false);
        when(membershipRepository.findByUser(GYM, USER))
                .thenReturn(Optional.of(membership(LocalDate.of(2026, 11, 30))));
        when(attendanceService.occupancy(GYM))
                .thenReturn(new Occupancy(GYM, 5, 100, 5, "DISPONIBLE"));

        AccessDecision decision = service.validate(
                GYM, new ValidateAccessRequest(token, null));

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.reason()).isEqualTo("MEMBERSHIP_INACTIVE");
        verify(attendanceRepository, never()).open(anyLong(), anyLong(), any());
    }

    @Test
    @DisplayName("el personal entra aunque no tenga membresia")
    void permitePersonal() {
        String token = qrTokenService.generate(USER, GYM, CREDENTIAL);

        when(credentialRepository.findById(GYM, CREDENTIAL))
                .thenReturn(Optional.of(credential(true)));
        when(memberRepository.find(GYM, USER)).thenReturn(Optional.of(member("TRAINER")));
        when(attemptRepository.existsAllowed(eq(GYM), anyString())).thenReturn(false);
        when(attendanceRepository.findOpen(GYM, USER)).thenReturn(Optional.empty());
        when(attendanceService.occupancy(GYM))
                .thenReturn(new Occupancy(GYM, 5, 100, 5, "DISPONIBLE"));
        when(attendanceRepository.open(eq(GYM), eq(USER), any()))
                .thenReturn(new AttendanceSession(11L, GYM, USER, NOW, null, null, null));

        AccessDecision decision = service.validate(
                GYM, new ValidateAccessRequest(token, null));

        assertThat(decision.allowed()).isTrue();
        assertThat(decision.membershipState()).isEqualTo("STAFF");
    }

    @Test
    @DisplayName("deniega la entrada cuando el aforo esta completo")
    void deniegaAforoCompleto() {
        String token = qrTokenService.generate(USER, GYM, CREDENTIAL);

        when(credentialRepository.findById(GYM, CREDENTIAL))
                .thenReturn(Optional.of(credential(true)));
        when(memberRepository.find(GYM, USER)).thenReturn(Optional.of(member("MEMBER")));
        when(attemptRepository.existsAllowed(eq(GYM), anyString())).thenReturn(false);
        when(membershipRepository.findByUser(GYM, USER))
                .thenReturn(Optional.of(membership(LocalDate.of(2026, 12, 31))));
        when(attendanceRepository.findOpen(GYM, USER)).thenReturn(Optional.empty());
        when(attendanceService.occupancy(GYM))
                .thenReturn(new Occupancy(GYM, 100, 100, 100, "LLENO"));

        AccessDecision decision = service.validate(
                GYM, new ValidateAccessRequest(token, null));

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.reason()).isEqualTo("OCCUPANCY_FULL");
        verify(attendanceRepository, never()).open(anyLong(), anyLong(), any());
    }

    @Test
    @DisplayName("toma el lock de la sede antes de consultar el aforo y abrir la sesion")
    void serializaCheckIn() {
        String token = qrTokenService.generate(USER, GYM, CREDENTIAL);

        when(credentialRepository.findById(GYM, CREDENTIAL))
                .thenReturn(Optional.of(credential(true)));
        when(memberRepository.find(GYM, USER)).thenReturn(Optional.of(member("MEMBER")));
        when(attemptRepository.existsAllowed(eq(GYM), anyString())).thenReturn(false);
        when(membershipRepository.findByUser(GYM, USER))
                .thenReturn(Optional.of(membership(LocalDate.of(2026, 12, 31))));
        when(attendanceRepository.findOpen(GYM, USER)).thenReturn(Optional.empty());
        when(attendanceService.occupancy(GYM))
                .thenReturn(new Occupancy(GYM, 0, 1, 0, "DISPONIBLE"));
        when(attendanceRepository.open(GYM, USER, null))
                .thenReturn(new AttendanceSession(11L, GYM, USER, NOW, null, null, null));

        service.validate(GYM, new ValidateAccessRequest(token, null));

        InOrder order = org.mockito.Mockito.inOrder(attendanceRepository, attendanceService);
        order.verify(attendanceRepository).lockGym(GYM);
        order.verify(attendanceService).occupancy(GYM);
        order.verify(attendanceRepository).open(GYM, USER, null);
    }

    @Test
    @DisplayName("rechaza un QR de otra sede")
    void rechazaOtraSede() {
        String token = qrTokenService.generate(USER, 99L, CREDENTIAL);

        assertThatThrownBy(() -> service.validate(
                GYM, new ValidateAccessRequest(token, null)))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).code())
                .isEqualTo("QR_WRONG_GYM");
        verify(attemptRepository, never()).insert(
                anyLong(), any(), any(), any(), any(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("rechaza un dispositivo no registrado")
    void rechazaDispositivoDesconocido() {
        String token = qrTokenService.generate(USER, GYM, CREDENTIAL);

        when(credentialRepository.findById(GYM, CREDENTIAL))
                .thenReturn(Optional.of(credential(true)));
        when(memberRepository.find(GYM, USER)).thenReturn(Optional.of(member("MEMBER")));
        when(deviceRepository.findByCode(GYM, "tablet-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.validate(
                GYM, new ValidateAccessRequest(token, "tablet-1")))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).code())
                .isEqualTo("DEVICE_NOT_REGISTERED");
    }

    @Test
    @DisplayName("asocia el intento al dispositivo registrado")
    void registraDispositivo() {
        String token = qrTokenService.generate(USER, GYM, CREDENTIAL);
        AccessDevice device = new AccessDevice(
                DEVICE, GYM, "Recepcion", "tablet-1", true, null, NOW);

        when(credentialRepository.findById(GYM, CREDENTIAL))
                .thenReturn(Optional.of(credential(true)));
        when(memberRepository.find(GYM, USER)).thenReturn(Optional.of(member("MEMBER")));
        when(deviceRepository.findByCode(GYM, "tablet-1")).thenReturn(Optional.of(device));
        when(attemptRepository.existsAllowed(eq(GYM), anyString())).thenReturn(false);
        when(membershipRepository.findByUser(GYM, USER))
                .thenReturn(Optional.of(membership(LocalDate.of(2026, 12, 31))));
        when(attendanceRepository.findOpen(GYM, USER)).thenReturn(Optional.empty());
        when(attendanceService.occupancy(GYM))
                .thenReturn(new Occupancy(GYM, 5, 100, 5, "DISPONIBLE"));
        when(attendanceRepository.open(GYM, USER, DEVICE))
                .thenReturn(new AttendanceSession(11L, GYM, USER, NOW, null, DEVICE, null));

        AccessDecision decision = service.validate(
                GYM, new ValidateAccessRequest(token, "tablet-1"));

        assertThat(decision.allowed()).isTrue();
        verify(deviceRepository).touch(DEVICE);
        verify(attemptRepository).insert(
                eq(GYM), eq(USER), eq(DEVICE), eq(CREDENTIAL), anyString(),
                eq("QR"), eq("ALLOW"), eq("CHECK_IN"));
    }
}
