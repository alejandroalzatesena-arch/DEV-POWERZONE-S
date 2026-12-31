import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { NotificationsService } from './notifications.service';

describe('NotificationsService', () => {
  let service: NotificationsService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(NotificationsService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('obtiene el centro y el contador de no leidas', () => {
    let unread = -1;
    service.list().subscribe((inbox) => (unread = inbox.unread));
    http.expectOne((r) => r.url === '/api/v1/notifications' && r.method === 'GET')
      .flush({ items: [], unread: 3 });
    expect(unread).toBe(3);

    service.unreadCount().subscribe();
    http.expectOne('/api/v1/notifications/unread-count').flush({ unread: 3 });
  });

  it('guarda preferencias y registra suscripcion push', () => {
    service.savePreference({ eventType: 'BOOKING_REMINDER', channel: 'PUSH', enabled: false }).subscribe();
    const prefRequest = http.expectOne('/api/v1/notifications/preferences');
    expect(prefRequest.request.method).toBe('PUT');
    expect(prefRequest.request.body).toMatchObject({ enabled: false });
    prefRequest.flush({ id: 1, eventType: 'BOOKING_REMINDER', channel: 'PUSH', enabled: false });

    service.subscribePush({ endpoint: 'https://push.example/1', p256dh: 'k', auth: 'a' }).subscribe();
    const subRequest = http.expectOne('/api/v1/notifications/push-subscriptions');
    expect(subRequest.request.method).toBe('POST');
    subRequest.flush({});
  });

  it('publica notificaciones a una audiencia', () => {
    let recipients = 0;
    service.publish({ title: 'Aviso', body: 'Texto', audienceType: 'ROLE', targetRole: 'MEMBER' })
      .subscribe((r) => (recipients = r.recipients));
    const req = http.expectOne('/api/v1/notifications/publish');
    expect(req.request.method).toBe('POST');
    req.flush({ recipients: 7 });
    expect(recipients).toBe(7);
  });
});
