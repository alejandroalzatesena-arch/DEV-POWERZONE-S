import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { PzNotifications } from './pz-notifications';

describe('PzNotifications', () => {
  let fixture: ComponentFixture<PzNotifications>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PzNotifications],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).updateUser({
      id: 1, gymId: 1, role: 'MEMBER', firstName: 'Ana', lastName: 'Lu',
      email: 'a@p.com', active: true,
    } as any);
    fixture = TestBed.createComponent(PzNotifications);
    fixture.detectChanges();
    http.expectOne((r) => r.url === '/api/v1/notifications' && r.method === 'GET')
      .flush({ items: [], unread: 0 });
    http.expectOne('/api/v1/notifications/preferences').flush([]);
  });

  afterEach(() => {
    fixture.destroy();
    http.verify();
  });

  it('marca una notificacion como leida y descuenta el contador', () => {
    const component = fixture.componentInstance;
    component['load']();
    http.expectOne((r) => r.url === '/api/v1/notifications' && r.method === 'GET').flush({
      items: [{ id: 11, eventType: 'BOOKING_CONFIRMED', category: 'CLASS', title: 'Reserva', body: 'Confirmada', link: null, createdAt: '2026-12-31T10:00:00Z', readAt: null }],
      unread: 1,
    });
    http.expectOne('/api/v1/notifications/preferences').flush([]);
    fixture.detectChanges();
    expect(component['unread']()).toBe(1);

    component['markRead'](11);
    const req = http.expectOne('/api/v1/notifications/11/read');
    expect(req.request.method).toBe('PATCH');
    req.flush({ id: 11, readAt: '2026-12-31T11:00:00Z' });
    expect(component['unread']()).toBe(0);
  });

  it('actualiza preferencias por evento y canal', () => {
    fixture.componentInstance['togglePreference']('BOOKING_REMINDER', 'EMAIL', false);
    const req = http.expectOne('/api/v1/notifications/preferences');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ eventType: 'BOOKING_REMINDER', channel: 'EMAIL', enabled: false });
    req.flush({ id: 3, eventType: 'BOOKING_REMINDER', channel: 'EMAIL', enabled: false });
    expect(fixture.componentInstance['isEnabled']('BOOKING_REMINDER', 'EMAIL')).toBe(false);
  });
});
