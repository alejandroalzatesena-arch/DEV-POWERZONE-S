import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { PzClasses } from './pz-classes';

function userSession(role: string) {
  return { id: 1, gymId: 1, role, firstName: 'Admin', lastName: 'User', email: 'a@p.com', active: true } as any;
}

const futureStart = new Date(Date.now() + 86_400_000).toISOString();
const futureEnd = new Date(Date.now() + 90_000_000).toISOString();

const sessionFixture = {
  id: 77, classId: 5, className: 'HIIT', location: 'Sala 1', trainerId: 10,
  trainerName: 'Ana Coach', startsAt: futureStart, endsAt: futureEnd,
  capacity: 20, bookedCount: 1, availableSpots: 19, bookedByMe: false,
  myBookingId: null, status: 'SCHEDULED', notes: null,
};

const bookingFixture = {
  id: 101, sessionId: 77, userId: 1, status: 'BOOKED', origin: 'DIRECT', bookedAt: futureStart,
  cancelledAt: null, className: 'HIIT', location: 'Sala 1', startsAt: futureStart, endsAt: futureEnd,
};

const waitlistFixture = {
  id: 9, sessionId: 77, userId: 1, status: 'WAITING', position: 2, totalWaiting: 3,
  joinedAt: futureStart, assignedAt: null, assignedBookingId: null,
  className: 'HIIT', location: 'Sala 1', startsAt: futureStart, endsAt: futureEnd,
};

const notificationFixture = {
  id: 3, type: 'SPOT_ASSIGNED', sessionId: 77, bookingId: 101,
  title: 'Cupo asignado en HIIT', message: 'Se liberó un cupo y fuiste inscrito automáticamente.',
  createdAt: futureStart, readAt: null,
};

let http: HttpTestingController;
let fixture: ComponentFixture<PzClasses> | null = null;

async function setup(role: string) {
  await TestBed.configureTestingModule({
    imports: [PzClasses],
    providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
  }).compileComponents();
  http = TestBed.inject(HttpTestingController);
  TestBed.inject(AuthService).updateUser(userSession(role));
}

function flushLoads(role = 'ADMIN', sessions: any[] = [sessionFixture]) {
  http.expectOne((r) => r.url === '/api/v1/classes' && r.method === 'GET').flush([
    { id: 5, name: 'HIIT', description: 'Cardio', trainerId: 10, location: 'Sala 1', capacity: 20, status: 'ACTIVE', createdAt: '2026-12-20T00:00:00Z' }
  ]);
  http.expectOne((r) => r.url === '/api/v1/classes/sessions' && r.method === 'GET').flush(sessions);
  http.expectOne((r) => r.url === '/api/v1/me/class-bookings' && r.method === 'GET').flush([]);
  http.expectOne((r) => r.url === '/api/v1/me/class-waitlist' && r.method === 'GET').flush([]);
  http.expectOne((r) => r.url === '/api/v1/me/class-notifications' && r.method === 'GET').flush([]);
  if (role !== 'MEMBER') {
    http.expectOne('/api/v1/users').flush([
      { id: 10, gymId: 1, role: 'TRAINER', firstName: 'Ana', lastName: 'Coach', email: 'coach@p.com', active: true }
    ]);
  }
}

afterEach(() => { fixture?.destroy(); fixture = null; http.verify(); });

describe('PzClasses', () => {
  beforeEach(async () => { await setup('ADMIN'); });

  function create(role = 'ADMIN') {
    fixture = TestBed.createComponent(PzClasses);
    fixture.detectChanges();
    flushLoads(role);
    fixture.detectChanges();
    return fixture;
  }

  it('lista clases y sesiones', () => {
    const f = create();
    const text = f.nativeElement.textContent as string;
    expect(text).toContain('HIIT');
    expect(text).toContain('Sala 1');
    expect(text).toContain('Ana Coach');
    expect(text).toContain('Programada');
    expect(text).toContain('19 libres');
  });

  it('crea una clase', () => {
    const f = create();
    const c = f.componentInstance as any;
    c.newClass();
    c.classForm.patchValue({ name: 'Yoga', location: 'Sala 2', trainerId: '10', capacity: 15, status: 'ACTIVE' });
    c.saveClass();
    const req = http.expectOne('/api/v1/classes');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.name).toBe('Yoga');
    req.flush({ id: 6, name: 'Yoga', description: null, trainerId: 10, location: 'Sala 2', capacity: 15, status: 'ACTIVE', createdAt: '2026-12-20T00:00:00Z' });
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Yoga');
  });

  it('programa una sesion', () => {
    const f = create();
    const c = f.componentInstance as any;
    c.sessionForm.patchValue({ classId: '5', trainerId: '10', startsAt: futureStart.slice(0, 16), endsAt: futureEnd.slice(0, 16), capacity: 20, notes: '' });
    c.saveSession();
    const req = http.expectOne('/api/v1/classes/5/sessions');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.capacity).toBe(20);
    req.flush({ ...sessionFixture, id: 78 });
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('HIIT');
  });
});

describe('PzClasses (miembro)', () => {
  beforeEach(async () => { await setup('MEMBER'); });

  function createMember(sessions: any[] = [sessionFixture]) {
    fixture = TestBed.createComponent(PzClasses);
    fixture.detectChanges();
    flushLoads('MEMBER', sessions);
    fixture.detectChanges();
    return fixture;
  }

  it('reserva y cancela una sesion', () => {
    const f = createMember();
    const c = f.componentInstance as any;
    expect(c.canManage()).toBe(false);
    c.book(sessionFixture);
    const bookReq = http.expectOne('/api/v1/classes/sessions/77/bookings');
    expect(bookReq.request.method).toBe('POST');
    bookReq.flush(bookingFixture);
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Reservada');
    expect(c.sessions()[0].availableSpots).toBe(18);

    c.cancel(c.sessions()[0]);
    const cancelReq = http.expectOne('/api/v1/classes/sessions/77/bookings/me');
    expect(cancelReq.request.method).toBe('DELETE');
    cancelReq.flush({ ...bookingFixture, status: 'CANCELLED' });
    f.detectChanges();
    expect(c.sessions()[0].bookedByMe).toBe(false);
    flushLoads('MEMBER');
    f.detectChanges();
  });

  it('se une y sale de la lista de espera cuando la sesion esta llena', () => {
    const fullSession = { ...sessionFixture, bookedCount: 20, availableSpots: 0 };
    const f = createMember([fullSession]);
    const c = f.componentInstance as any;
    expect(c.canJoinWaitlist(fullSession)).toBe(true);
    c.joinWaitlist(fullSession);
    const joinReq = http.expectOne('/api/v1/classes/sessions/77/waitlist');
    expect(joinReq.request.method).toBe('POST');
    joinReq.flush({ ...waitlistFixture, position: 1, totalWaiting: 1 });
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('En espera #1');

    c.leaveWaitlist(77);
    const leaveReq = http.expectOne('/api/v1/classes/sessions/77/waitlist/me');
    expect(leaveReq.request.method).toBe('DELETE');
    leaveReq.flush({ ...waitlistFixture, status: 'LEFT' });
    f.detectChanges();
    expect(c.isWaitlisted(fullSession)).toBe(false);
  });

  it('muestra notificaciones de cupo asignado y permite marcarlas como leidas', () => {
    const f = TestBed.createComponent(PzClasses);
    fixture = f;
    f.detectChanges();
    http.expectOne((r) => r.url === '/api/v1/classes' && r.method === 'GET').flush([
      { id: 5, name: 'HIIT', description: 'Cardio', trainerId: 10, location: 'Sala 1', capacity: 20, status: 'ACTIVE', createdAt: '2026-12-20T00:00:00Z' }
    ]);
    http.expectOne((r) => r.url === '/api/v1/classes/sessions' && r.method === 'GET').flush([sessionFixture]);
    http.expectOne('/api/v1/me/class-bookings').flush([bookingFixture]);
    http.expectOne('/api/v1/me/class-waitlist').flush([{ ...waitlistFixture, status: 'ASSIGNED' }]);
    http.expectOne('/api/v1/me/class-notifications').flush([notificationFixture]);
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('1 sin leer');
    expect(f.nativeElement.textContent).toContain('Cupo asignado en HIIT');

    const c = f.componentInstance as any;
    c.markNotificationRead(notificationFixture);
    const req = http.expectOne('/api/v1/me/class-notifications/3/read');
    expect(req.request.method).toBe('PATCH');
    req.flush({ ...notificationFixture, readAt: futureEnd });
    f.detectChanges();
    expect(c.unreadNotifications().length).toBe(0);
  });
});
