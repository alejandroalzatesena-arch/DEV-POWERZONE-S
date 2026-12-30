import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AccessAttempt, AccessDecision } from '../../core/access/access.models';
import { ToastService } from '../../core/ui/toast.service';
import { PzReception } from './pz-reception';

const zxing = vi.hoisted(() => ({ decodeFromConstraints: vi.fn() }));

vi.mock('@zxing/browser', () => ({
  BrowserQRCodeReader: class {
    decodeFromConstraints = zxing.decodeFromConstraints;
  },
}));

async function settle(): Promise<void> {
  await Promise.resolve();
  await Promise.resolve();
}

const decision: AccessDecision = {
  allowed: true,
  result: 'ALLOW',
  reason: 'CHECK_IN',
  message: 'Acceso autorizado. Entrada registrada.',
  userId: 7,
  memberName: 'Ana Perez',
  membershipState: 'ACTIVE',
  attendanceState: 'CHECK_IN',
  attendanceSince: '2026-12-04T12:00:00Z',
  occupancy: { current: 5, maxCapacity: 100, percent: 5, level: 'DISPONIBLE' },
};

const attempt: AccessAttempt = {
  id: 1,
  userId: 7,
  memberName: 'Ana Perez',
  deviceId: null,
  deviceName: null,
  result: 'ALLOW',
  reason: 'CHECK_IN',
  source: 'QR',
  occurredAt: '2026-12-04T12:00:00Z',
};

describe('PzReception', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<PzReception> | null = null;

  beforeEach(async () => {
    localStorage.clear();
    zxing.decodeFromConstraints.mockResolvedValue({ stop: vi.fn() });
    await TestBed.configureTestingModule({
      imports: [PzReception],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    fixture?.destroy();
    fixture = null;
    localStorage.clear();
    http.verify();
  });

  async function create(): Promise<ComponentFixture<PzReception>> {
    fixture = TestBed.createComponent(PzReception);
    fixture.detectChanges();
    http.expectOne('/api/v1/access/attempts?limit=12').flush([]);
    await settle();
    fixture.detectChanges();
    return fixture;
  }

  it('inicia la camara y carga los ultimos intentos', async () => {
    const created = await create();

    expect(zxing.decodeFromConstraints).toHaveBeenCalledWith(
      expect.objectContaining({ video: expect.any(Object) }),
      'pz-scan-video',
      expect.any(Function),
    );
    expect(created.nativeElement.textContent).toContain('Detener camara');
    expect(created.nativeElement.textContent).toContain('Aun no hay intentos registrados.');
  });

  it('valida el token escaneado y muestra la entrada autorizada', async () => {
    const created = await create();
    const component = created.componentInstance as unknown as {
      handleToken: (token: string) => void;
    };

    component.handleToken('token-1');

    const request = http.expectOne('/api/v1/access/validate');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ token: 'token-1', deviceCode: null });
    request.flush({ ...decision, occupancy: decision.occupancy });

    http.expectOne('/api/v1/access/attempts?limit=12').flush([attempt]);
    created.detectChanges();

    const text = created.nativeElement.textContent as string;
    expect(text).toContain('AUTORIZADO');
    expect(text).toContain('Entrada registrada');
    expect(text).toContain('Ana Perez');
    expect(text).toContain('5');
    expect(text).toContain('Disponible');
  });

  it('ignora el mismo token escaneado dos veces seguidas', async () => {
    const created = await create();
    const component = created.componentInstance as unknown as {
      handleToken: (token: string) => void;
    };

    component.handleToken('token-1');
    http.expectOne('/api/v1/access/validate').flush(decision);
    http.expectOne('/api/v1/access/attempts?limit=12').flush([attempt]);

    component.handleToken('token-1');

    http.expectNone('/api/v1/access/validate');
  });

  it('muestra el motivo cuando el acceso es denegado', async () => {
    const created = await create();
    const component = created.componentInstance as unknown as {
      handleToken: (token: string) => void;
    };

    component.handleToken('token-expirado');
    http.expectOne('/api/v1/access/validate').flush({
      ...decision,
      allowed: false,
      result: 'DENY',
      reason: 'QR_EXPIRED',
      message: 'El codigo expiro.',
      attendanceState: null,
    });
    http.expectOne('/api/v1/access/attempts?limit=12').flush([]);
    created.detectChanges();

    const text = created.nativeElement.textContent as string;
    expect(text).toContain('DENEGADO');
    expect(text).toContain('QR expirado');
  });

  it('guarda intentos en modo offline y los sincroniza al volver online', async () => {
    const created = await create();
    const component = created.componentInstance as unknown as {
      handleToken: (token: string) => void;
      toggleOfflineMode: () => void;
      queued: () => { clientId: string; token: string }[];
    };

    component.toggleOfflineMode();
    component.handleToken('token-offline');
    created.detectChanges();

    http.expectNone('/api/v1/access/validate');
    expect(component.queued().length).toBe(1);
    expect(created.nativeElement.textContent).toContain('PENDIENTE');
    expect(localStorage.getItem('powerzone.offline.access.1')).toContain('token-offline');

    component.toggleOfflineMode();
    const syncReq = http.expectOne('/api/v1/access/offline-sync');
    expect(syncReq.request.method).toBe('POST');
    expect(syncReq.request.body.attempts[0].token).toBe('token-offline');
    syncReq.flush({
      received: 1, allowed: 1, denied: 0, alreadySynced: 0,
      items: [{ clientId: component.queued()[0].clientId, allowed: true, result: 'ALLOW',
        reason: 'CHECK_IN', message: 'Acceso autorizado.', memberName: 'Ana Perez', alreadySynced: false }],
    });
    http.expectOne('/api/v1/access/attempts?limit=12').flush([attempt]);
    created.detectChanges();
    expect(component.queued().length).toBe(0);
    expect(created.nativeElement.textContent).toContain('Última sincronización');
  });

  it('guarda el codigo de dispositivo en localStorage', async () => {
    const created = await create();
    const component = created.componentInstance as unknown as {
      deviceCode: { set: (value: string) => void };
      saveDeviceCode: () => void;
    };

    component.deviceCode.set(' tablet-1 ');
    component.saveDeviceCode();

    expect(localStorage.getItem('pz-access-device-code')).toBe('tablet-1');
    expect(TestBed.inject(ToastService).toasts().at(-1)?.message).toContain(
      'Codigo de dispositivo guardado',
    );
  });
});
