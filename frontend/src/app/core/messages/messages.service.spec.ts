import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { MessagesService } from './messages.service';

describe('MessagesService', () => {
  let service: MessagesService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(MessagesService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('consulta bandeja, enviados y confirmaciones', () => {
    service.inbox(true, 10).subscribe();
    const inbox = http.expectOne((r) => r.url === '/api/v1/messages/inbox' && r.method === 'GET');
    expect(inbox.request.params.get('unread')).toBe('true');
    inbox.flush({ items: [], unread: 0 });

    service.sent().subscribe();
    http.expectOne((r) => r.url === '/api/v1/messages/sent').flush([]);

    service.ack(4).subscribe();
    const ack = http.expectOne('/api/v1/messages/4/ack');
    expect(ack.request.method).toBe('PATCH');
    ack.flush({ id: 4, ackByMe: true });
  });

  it('envia mensajes a una audiencia', () => {
    service.send({ audienceType: 'INDIVIDUAL', userIds: [2, 3], title: 'Hola', body: 'Aviso' }).subscribe();
    const req = http.expectOne('/api/v1/messages');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.userIds).toEqual([2, 3]);
    req.flush({ id: 9, recipientCount: 2 });
  });
});
