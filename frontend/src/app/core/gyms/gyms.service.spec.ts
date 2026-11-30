import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { Gym, GymConfigRequest, GymRequest } from './gym.models';
import { GymsService } from './gyms.service';

const gym: Gym = {
  id: 1,
  name: 'PowerZone Centro',
  slug: 'powerzone-centro',
  legalName: 'PowerZone S.A.S.',
  email: 'contacto@powerzone.test',
  phone: '3001234567',
  address: 'Calle 10 # 20-30',
  city: 'Medellin',
  country: 'CO',
  timezone: 'America/Bogota',
  logoUrl: null,
  primaryColor: '#E53935',
  accentColor: '#111827',
  openingTime: '05:00',
  closingTime: '22:00',
  maxCapacity: 200,
  active: true,
};

const request: GymRequest = {
  name: 'PowerZone Norte',
  slug: 'powerzone-norte',
  timezone: 'America/Bogota',
  primaryColor: '#E53935',
  accentColor: '#111827',
  openingTime: '05:00',
  closingTime: '22:00',
  maxCapacity: 150,
};

describe('GymsService', () => {
  let service: GymsService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(GymsService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('obtiene el gimnasio actual', () => {
    let result: Gym | undefined;
    service.current().subscribe((value) => (result = value));

    const req = http.expectOne('/api/v1/gyms/current');
    expect(req.request.method).toBe('GET');
    req.flush(gym);

    expect(result?.slug).toBe('powerzone-centro');
  });

  it('actualiza la configuracion del gimnasio actual', () => {
    const payload: GymConfigRequest = { name: gym.name, timezone: gym.timezone };

    service.updateCurrent(payload).subscribe();

    const req = http.expectOne('/api/v1/gyms/current');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual(payload);
    req.flush({ ...gym, name: 'PowerZone Centro' });
  });

  it('lista todos los gimnasios para super administracion', () => {
    service.list().subscribe();

    const req = http.expectOne('/api/v1/gyms');
    expect(req.request.method).toBe('GET');
    req.flush([gym]);
  });

  it('crea un gimnasio', () => {
    service.create(request).subscribe();

    const req = http.expectOne('/api/v1/gyms');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(request);
    req.flush({ ...request, id: 2, active: true });
  });

  it('actualiza un gimnasio por id', () => {
    service.update(7, request).subscribe();

    const req = http.expectOne('/api/v1/gyms/7');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual(request);
    req.flush({ ...request, id: 7, active: true });
  });
});
