import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AdminKpiResponse } from './admin.models';
import { AdminService } from './admin.service';

const kpis: AdminKpiResponse = {
  activeMembers: 120,
  newMembers30d: 18,
  activeRoutines: 42,
  paymentsCompleted30d: 64,
  revenueCents30d: 5_760_000,
  expiringMemberships7d: 9,
};

describe('AdminService', () => {
  let service: AdminService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AdminService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('consulta los KPIs del gimnasio actual', () => {
    let result: AdminKpiResponse | undefined;
    service.kpis().subscribe((value) => (result = value));

    const request = http.expectOne('/api/v1/admin/kpis');
    expect(request.request.method).toBe('GET');
    request.flush(kpis);

    expect(result?.activeMembers).toBe(120);
    expect(result?.revenueCents30d).toBe(5_760_000);
  });
});
