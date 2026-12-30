import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { PzClasses } from './pz-classes';

function setSession(role: string) {
  localStorage.setItem('powerzone.session', JSON.stringify({
    accessToken: 'token', accessTokenExpiresAt: '2099-01-01T00:00:00Z',
    refreshToken: 'refresh', refreshTokenExpiresAt: '2099-01-01T00:00:00Z',
    tokenType: 'Bearer', user: { id: 1, gymId: 1, role, firstName: 'Admin', lastName: 'User', email: 'a@p.com', active: true }
  }));
}

describe('PzClasses', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<PzClasses> | null = null;

  beforeEach(async () => {
    localStorage.clear();
    setSession('ADMIN');
    await TestBed.configureTestingModule({
      imports: [PzClasses],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService);
  });

  afterEach(() => { fixture?.destroy(); fixture = null; http.verify(); localStorage.clear(); });

  function create() {
    fixture = TestBed.createComponent(PzClasses);
    fixture.detectChanges();
    http.expectOne((r) => r.url === '/api/v1/classes' && r.method === 'GET').flush([
      { id: 5, name: 'HIIT', description: 'Cardio', trainerId: 10, location: 'Sala 1', capacity: 20, status: 'ACTIVE', createdAt: '2026-12-20T00:00:00Z' }
    ]);
    http.expectOne((r) => r.url === '/api/v1/classes/sessions' && r.method === 'GET').flush([
      { id: 77, classId: 5, className: 'HIIT', location: 'Sala 1', trainerId: 10, trainerName: 'Ana Coach', startsAt: '2026-12-20T10:00:00Z', endsAt: '2026-12-20T11:00:00Z', capacity: 20, status: 'SCHEDULED', notes: null }
    ]);
    http.expectOne('/api/v1/users').flush([
      { id: 10, gymId: 1, role: 'TRAINER', firstName: 'Ana', lastName: 'Coach', email: 'coach@p.com', active: true }
    ]);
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
    c.sessionForm.patchValue({ classId: '5', trainerId: '10', startsAt: '2026-12-21T10:00', endsAt: '2026-12-21T11:00', capacity: 20, notes: '' });
    c.saveSession();
    const req = http.expectOne('/api/v1/classes/5/sessions');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.capacity).toBe(20);
    req.flush({ id: 78, classId: 5, className: 'HIIT', location: 'Sala 1', trainerId: 10, trainerName: 'Ana Coach', startsAt: '2026-12-21T10:00:00Z', endsAt: '2026-12-21T11:00:00Z', capacity: 20, status: 'SCHEDULED', notes: null });
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('HIIT');
  });
});
