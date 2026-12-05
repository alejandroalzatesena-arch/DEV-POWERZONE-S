import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { signal } from '@angular/core';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import {
  AttendanceSession,
  Occupancy,
  OccupancyAggregates,
  OccupancyPoint,
} from '../../core/access/access.models';
import { ToastService } from '../../core/ui/toast.service';
import { PzAttendance } from './pz-attendance';

const sessions: AttendanceSession[] = [
  {
    id: 1,
    userId: 7,
    memberName: 'Ana Perez',
    checkInAt: '2026-12-04T12:00:00Z',
    checkOutAt: null,
    minutes: null,
  },
  {
    id: 2,
    userId: 8,
    memberName: 'Beto Ruiz',
    checkInAt: '2026-12-03T10:00:00Z',
    checkOutAt: '2026-12-03T11:00:00Z',
    minutes: 60,
  },
];

const occupancy: Occupancy = {
  current: 5,
  maxCapacity: 100,
  percent: 5,
  level: 'DISPONIBLE',
};

const history: OccupancyPoint[] = [
  { bucket: '2026-12-04T11:00:00Z', entries: 3, exits: 1, occupancy: 5 },
  { bucket: '2026-12-04T12:00:00Z', entries: 2, exits: 0, occupancy: 7 },
];

const aggregates: OccupancyAggregates = {
  from: '2026-12-01T00:00:00Z',
  to: '2026-12-04T23:59:59Z',
  granularity: 'hour',
  totalEntries: 42,
  totalExits: 31,
  uniqueMembers: 17,
  peakOccupancy: 9,
  averageOccupancy: 4.5,
  buckets: [
    { bucket: '2026-12-04T11:00:00Z', entries: 3, exits: 1, uniqueMembers: 3, occupancy: 5 },
    { bucket: '2026-12-04T12:00:00Z', entries: 2, exits: 0, uniqueMembers: 2, occupancy: 7 },
  ],
};

describe('PzAttendance', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<PzAttendance> | null = null;
  let isStaff: ReturnType<typeof signal<boolean>>;

  beforeEach(async () => {
    isStaff = signal(true);
    await TestBed.configureTestingModule({
      imports: [PzAttendance],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { isStaff } },
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    fixture?.destroy();
    fixture = null;
    vi.restoreAllMocks();
    http.verify();
  });

  function flushInitial(fixture: ComponentFixture<PzAttendance>): void {
    http.expectOne('/api/v1/attendance?limit=100').flush(sessions);
    http.expectOne('/api/v1/attendance/occupancy').flush(occupancy);
    http.expectOne('/api/v1/attendance/occupancy/history').flush(history);
    http
      .expectOne('/api/v1/attendance/occupancy/aggregates?granularity=hour')
      .flush(aggregates);
    fixture.detectChanges();
  }

  it('carga asistencias, aforo, historico y agregados para el personal', () => {
    fixture = TestBed.createComponent(PzAttendance);
    fixture.detectChanges();
    flushInitial(fixture);

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Ana Perez');
    expect(text).toContain('Beto Ruiz');
    expect(text).toContain('Dentro');
    expect(text).toContain('42');
    expect(text).toContain('17');
    expect(text).toContain('9');
    expect(text).toContain('4.5');
    expect(text).toContain('Resumen del periodo');
    expect(text).toContain('Reconciliar aforo');
  });

  it('aplica el rango de fechas y la granularidad', () => {
    fixture = TestBed.createComponent(PzAttendance);
    fixture.detectChanges();
    flushInitial(fixture);

    const component = fixture.componentInstance as unknown as {
      from: { set: (value: string) => void };
      to: { set: (value: string) => void };
      granularity: { set: (value: 'hour' | 'day') => void };
      load: () => void;
    };
    component.from.set('2026-12-01T08:00:00Z');
    component.to.set('2026-12-02T08:00:00Z');
    component.load();

    http
      .expectOne(
        (req) =>
          req.url === '/api/v1/attendance' &&
          req.params.get('from') === '2026-12-01T08:00:00.000Z' &&
          req.params.get('to') === '2026-12-02T08:00:00.000Z' &&
          req.params.get('limit') === '100',
      )
      .flush(sessions);
    http.expectOne('/api/v1/attendance/occupancy').flush(occupancy);
    http
      .expectOne(
        (req) =>
          req.url === '/api/v1/attendance/occupancy/history' &&
          req.params.get('from') === '2026-12-01T08:00:00.000Z' &&
          req.params.get('to') === '2026-12-02T08:00:00.000Z',
      )
      .flush(history);
    http
      .expectOne(
        (req) =>
          req.url === '/api/v1/attendance/occupancy/aggregates' &&
          req.params.get('granularity') === 'hour',
      )
      .flush(aggregates);
    fixture.detectChanges();

    component.granularity.set('day');
    component.load();
    http
      .expectOne(
        (req) =>
          req.url === '/api/v1/attendance/occupancy/aggregates' &&
          req.params.get('granularity') === 'day',
      )
      .flush({ ...aggregates, granularity: 'day' });
    http.expectOne('/api/v1/attendance/occupancy').flush(occupancy);
    http.expectOne((req) => req.url === '/api/v1/attendance').flush(sessions);
    http.expectOne((req) => req.url === '/api/v1/attendance/occupancy/history').flush(history);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Por dia');
  });

  it('reconcilia el aforo y recarga los datos', () => {
    fixture = TestBed.createComponent(PzAttendance);
    fixture.detectChanges();
    flushInitial(fixture);

    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true);
    const component = fixture.componentInstance as unknown as {
      reconcile: () => void;
    };

    component.reconcile();

    expect(confirm).toHaveBeenCalled();
    const request = http.expectOne('/api/v1/attendance/occupancy/reconcile');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ closeBefore: null });
    request.flush({
      closedSessions: 2,
      closedBefore: '2026-12-04T00:00:00Z',
      occupancy: { ...occupancy, current: 1 },
      reconciledAt: '2026-12-04T12:00:00Z',
    });

    http.expectOne('/api/v1/attendance?limit=100').flush(sessions);
    http.expectOne('/api/v1/attendance/occupancy').flush({ ...occupancy, current: 1 });
    http.expectOne('/api/v1/attendance/occupancy/history').flush(history);
    http
      .expectOne('/api/v1/attendance/occupancy/aggregates?granularity=hour')
      .flush(aggregates);
    fixture.detectChanges();

    expect(TestBed.inject(ToastService).toasts().at(-1)?.message).toContain(
      'Sesiones cerradas: 2',
    );
    expect(fixture.nativeElement.textContent).toContain('1');
  });

  it('no consulta historico ni agregados para un miembro', () => {
    isStaff.set(false);
    fixture = TestBed.createComponent(PzAttendance);
    fixture.detectChanges();

    http.expectOne('/api/v1/attendance?limit=100').flush([sessions[0]]);
    http.expectOne('/api/v1/attendance/occupancy').flush(occupancy);
    http.expectNone('/api/v1/attendance/occupancy/history');
    http.expectNone('/api/v1/attendance/occupancy/aggregates?granularity=hour');
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Tu historial de entradas y salidas');
    expect(text).not.toContain('Reconciliar aforo');
    expect(text).not.toContain('Historial de aforo');
  });
});
