import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { ReportsService } from './reports.service';

describe('ReportsService', () => {
  let service: ReportsService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ReportsService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('consulta ingresos con el rango de fechas', () => {
    let result: unknown;
    service.revenue('2026-11-01', '2026-11-30').subscribe((rows) => (result = rows));

    const request = http.expectOne(
      '/api/v1/reports/revenue?from=2026-11-01&to=2026-11-30',
    );
    expect(request.request.method).toBe('GET');
    request.flush([{ period: '2026-11', payments: 3, amountCents: 2500000 }]);

    expect(result).toEqual([{ period: '2026-11', payments: 3, amountCents: 2500000 }]);
  });

  it('consulta usuarios sin rango cuando no se envia', () => {
    service.users().subscribe();

    const request = http.expectOne('/api/v1/reports/users');
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('consulta el uso de rutinas', () => {
    service.routines().subscribe();

    const request = http.expectOne('/api/v1/reports/routines');
    expect(request.request.method).toBe('GET');
    request.flush([{ routineName: 'Fuerza', assignments: 4, activeAssignments: 3 }]);
  });

  it('descarga un export XLSX con el nombre sugerido por el servidor', () => {
    let filename: string | null = null;
    service.export('routines', 'xlsx', '2026-11-01', '2026-11-30').subscribe((file) => {
      filename = file.filename;
    });

    const request = http.expectOne(
      '/api/v1/reports/export?type=routines&format=xlsx&from=2026-11-01&to=2026-11-30',
    );
    expect(request.request.method).toBe('GET');
    expect(request.request.responseType).toBe('blob');
    request.flush(new Blob(['xlsx']), {
      headers: {
        'Content-Disposition': 'attachment; filename="reporte-rutinas.xlsx"',
      },
    });

    expect(filename).toBe('reporte-rutinas.xlsx');
  });
});
