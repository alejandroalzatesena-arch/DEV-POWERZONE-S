import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { ToastService } from '../../core/ui/toast.service';
import { PzInventory } from './pz-inventory';

const qrcode = vi.hoisted(() => ({ toDataURL: vi.fn() }));

vi.mock('qrcode', () => ({ default: { toDataURL: qrcode.toDataURL } }));

const equipmentFixture = {
  id: 7,
  gymId: 1,
  code: 'EQ-01',
  qrToken: 'tok123',
  qrPayload: 'PZ-EQ:tok123',
  name: 'Prensa pierna',
  type: 'STRENGTH',
  location: 'Sala peso',
  purchaseDate: null,
  status: 'OPERATIVE',
  nextMaintenanceDate: '2027-01-04',
  notes: null,
  createdAt: '2027-01-01T00:00:00Z',
  updatedAt: '2027-01-01T00:00:00Z',
};

const alertFixture = {
  equipmentId: 7,
  code: 'EQ-01',
  name: 'Prensa pierna',
  location: 'Sala peso',
  status: 'OPERATIVE',
  nextMaintenanceDate: '2027-01-04',
  daysUntilDue: 3,
  reason: 'Mantenimiento en 3 dias',
};

const guideFixture = {
  id: 1,
  gymId: 1,
  equipmentId: 7,
  instructions: 'Calentar antes de usar.',
  settingsRecommended: 'Asiento alto',
  safetyTips: 'Usar seguro.',
  commonMistakes: 'Bajar sin control',
  videoUrl: 'https://powerzone.app/guide',
  status: 'PUBLISHED',
  exerciseIds: [3],
  createdAt: null,
  updatedAt: null,
};

let http: HttpTestingController;
let auth: AuthService;
let fixture: ComponentFixture<PzInventory> | null = null;
let currentRole = 'ADMIN';

async function settle(): Promise<void> {
  await Promise.resolve();
  await Promise.resolve();
}

function userSession(role: string) {
  return { id: 1, gymId: 1, role, firstName: 'Admin', lastName: 'User', email: 'a@p.com', active: true } as any;
}

function flushLoads(withGuide = true) {
  http.expectOne((r) => r.url === '/api/v1/inventory' && r.method === 'GET').flush([equipmentFixture]);
  http.expectOne((r) => r.url === '/api/v1/inventory/alerts' && r.method === 'GET').flush([alertFixture]);
  http.expectOne('/api/v1/inventory/7/maintenance').flush([
    {
      id: 1, gymId: 1, equipmentId: 7, maintenanceDate: '2026-12-20', technician: 'Luis',
      description: 'Calibracion', cost: '100.00', createdAt: null,
    },
  ]);
  http.expectOne('/api/v1/inventory/7/guide').flush(
    withGuide ? guideFixture : { error: 'not found' },
    withGuide ? {} : { status: 404, statusText: 'Not Found' },
  );
}

beforeEach(async () => {
  qrcode.toDataURL.mockResolvedValue('data:image/png;base64,QR');
  await TestBed.configureTestingModule({
    imports: [PzInventory],
    providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
  }).compileComponents();
  http = TestBed.inject(HttpTestingController);
  auth = TestBed.inject(AuthService);
  auth.updateUser(userSession(currentRole));
});

afterEach(() => {
  fixture?.destroy();
  fixture = null;
  http.verify();
});

describe('PzInventory', () => {
  function create(role = 'ADMIN') {
    currentRole = role;
    auth.updateUser(userSession(role));
    fixture = TestBed.createComponent(PzInventory);
    fixture.detectChanges();
    flushLoads();
    fixture.detectChanges();
    return fixture;
  }

  it('lista equipos, genera el QR real y muestra estado y proximo mantenimiento', async () => {
    const f = create();
    await settle();
    f.detectChanges();
    const text = f.nativeElement.textContent as string;
    expect(text).toContain('EQ-01');
    expect(text).toContain('Prensa pierna');
    expect(text).toContain('Operativa');
    expect(text).toContain('PZ-EQ:tok123');
    expect(qrcode.toDataURL).toHaveBeenCalledWith('PZ-EQ:tok123', expect.any(Object));
    expect(f.nativeElement.querySelector('img.pz-qr')?.getAttribute('src')).toBe('data:image/png;base64,QR');
    expect(text).toContain('Calibracion');
  });

  it('muestra el panel de alertas y permite abrir la maquina', () => {
    const f = create();
    const tabs = f.nativeElement.querySelectorAll('.pz-tabs button');
    tabs[1].click();
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Mantenimiento en 3 dias');
    expect(f.nativeElement.textContent).toContain('Próxima');
    const buttons = Array.from(f.nativeElement.querySelectorAll('button')) as HTMLButtonElement[];
    const open = buttons.find((b) => (b.textContent as string).includes('Ver máquina'))!;
    open.click();
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('QR de la máquina');
  });

  it('muestra y guarda la guia de uso', () => {
    const f = create();
    const tabs = f.nativeElement.querySelectorAll('.pz-tabs button');
    tabs[2].click();
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Calentar antes de usar.');
    expect(f.nativeElement.textContent).toContain('Usar seguro.');
    const form = f.nativeElement.querySelector('form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit'));
    f.detectChanges();
    const req = http.expectOne('/api/v1/inventory/7/guide');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body.instructions).toBe('Calentar antes de usar.');
    expect(req.request.body.exerciseIds).toEqual([3]);
    req.flush(guideFixture);
  });

  it('crea una maquina nueva con codigo unico y QR', () => {
    const f = create();
    const buttons = Array.from(f.nativeElement.querySelectorAll('button')) as HTMLButtonElement[];
    const newBtn = buttons.find((b) => (b.textContent as string).includes('Nueva máquina'))!;
    newBtn.click();
    f.detectChanges();
    const form = f.nativeElement.querySelector('form') as HTMLFormElement;
    const component = f.componentInstance as any;
    component.equipmentForm.patchValue({
      code: 'EQ-02', name: 'Cinta', type: 'CARDIO', location: 'Sala cardio', status: 'OPERATIVE',
    });
    form.dispatchEvent(new Event('submit'));
    f.detectChanges();
    const req = http.expectOne('/api/v1/inventory');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.code).toBe('EQ-02');
    req.flush({ ...equipmentFixture, id: 8, code: 'EQ-02', name: 'Cinta', qrPayload: 'PZ-EQ:newtoken' });
    http.expectOne((r) => r.url === '/api/v1/inventory' && r.method === 'GET').flush([equipmentFixture]);
    http.expectOne((r) => r.url === '/api/v1/inventory/alerts' && r.method === 'GET').flush([alertFixture]);
  });

  it('resuelve un QR escaneado a traves de la API', () => {
    const f = create();
    (f.componentInstance as any).handleScan('PZ-EQ:tok123');
    f.detectChanges();
    const req = http.expectOne('/api/v1/inventory/qr/PZ-EQ%3Atok123');
    expect(req.request.method).toBe('GET');
    req.flush(equipmentFixture);
    expect(TestBed.inject(ToastService).toasts().some((t) => t.message.includes('QR leído: EQ-01'))).toBe(true);
  });

  it('oculta formularios de escritura para entrenadores', () => {
    const f = create('TRAINER');
    expect(f.nativeElement.textContent).not.toContain('Nueva máquina');
    expect(f.nativeElement.textContent).not.toContain('Guardar máquina');
    expect(f.nativeElement.textContent).toContain('Prensa pierna');
  });
});
