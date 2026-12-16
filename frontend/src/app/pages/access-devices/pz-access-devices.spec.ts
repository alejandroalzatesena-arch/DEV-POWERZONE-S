import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AccessDevice } from '../../core/access/access.models';
import { ToastService } from '../../core/ui/toast.service';
import { PzAccessDevices } from './pz-access-devices';

const device: AccessDevice = {
  id: 1,
  name: 'Recepcion principal',
  code: 'tablet-recepcion-1',
  active: true,
  lastSeenAt: null,
  createdAt: '2026-12-01T10:00:00Z',
};

describe('PzAccessDevices', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<PzAccessDevices> | null = null;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PzAccessDevices],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    fixture?.destroy();
    fixture = null;
    http.verify();
  });

  function create(): ComponentFixture<PzAccessDevices> {
    fixture = TestBed.createComponent(PzAccessDevices);
    fixture.detectChanges();
    http.expectOne('/api/v1/access/devices').flush([device]);
    fixture.detectChanges();
    return fixture;
  }

  it('lista los dispositivos con su estado y ultimo uso', () => {
    const created = create();

    const text = created.nativeElement.textContent as string;
    expect(text).toContain('Recepcion principal');
    expect(text).toContain('tablet-recepcion-1');
    expect(text).toContain('Activo');
    expect(text).toContain('Nunca');
  });

  it('registra un dispositivo y recarga la lista', () => {
    const created = create();
    const component = created.componentInstance as unknown as {
      name: { set: (value: string) => void };
      code: { set: (value: string) => void };
      create: () => void;
    };

    component.name.set('Tablet nueva');
    component.code.set('tablet-nueva');
    component.create();

    const request = http.expectOne('/api/v1/access/devices');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ name: 'Tablet nueva', code: 'tablet-nueva' });
    request.flush({ ...device, id: 2, name: 'Tablet nueva', code: 'tablet-nueva' });

    http.expectOne('/api/v1/access/devices').flush([
      device,
      { ...device, id: 2, name: 'Tablet nueva', code: 'tablet-nueva' },
    ]);
    created.detectChanges();

    expect(created.nativeElement.textContent).toContain('Tablet nueva');
    expect(TestBed.inject(ToastService).toasts().at(-1)?.message).toContain(
      'Dispositivo registrado',
    );
  });

  it('exige nombre y codigo antes de registrar', () => {
    const created = create();
    const component = created.componentInstance as unknown as {
      name: { set: (value: string) => void };
      code: { set: (value: string) => void };
      create: () => void;
    };

    component.name.set('');
    component.code.set('');
    component.create();
    created.detectChanges();

    expect(created.nativeElement.textContent).toContain('Nombre y codigo son obligatorios.');
    http.expectNone('/api/v1/access/devices');
  });

  it('cambia el estado de un dispositivo', () => {
    const created = create();
    const component = created.componentInstance as unknown as {
      toggle: (device: AccessDevice) => void;
    };

    component.toggle(device);

    const request = http.expectOne('/api/v1/access/devices/1?active=false');
    expect(request.request.method).toBe('PATCH');
    request.flush({ ...device, active: false });
    created.detectChanges();

    expect(created.nativeElement.textContent).toContain('Inactivo');
    expect(TestBed.inject(ToastService).toasts().at(-1)?.message).toContain(
      'Dispositivo desactivado',
    );
  });

  it('muestra el error cuando falla la carga', () => {
    fixture = TestBed.createComponent(PzAccessDevices);
    fixture.detectChanges();

    http.expectOne('/api/v1/access/devices').flush(
      { code: 'FORBIDDEN', detail: 'No tienes permisos.' },
      { status: 403, statusText: 'Forbidden' },
    );
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('No tienes permisos.');
  });
});
