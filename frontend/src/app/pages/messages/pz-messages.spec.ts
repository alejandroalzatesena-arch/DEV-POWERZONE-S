import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { PzMessages } from './pz-messages';

const messageFixture = {
  id: 5, senderId: 1, senderName: 'Admin', audienceType: 'ALL', targetRole: null,
  title: 'Cierre', body: 'El gimnasio cierra a las 22:00', attachmentUrl: null, link: null,
  templateCode: null, sentAt: '2026-12-31T10:00:00Z', recipientCount: 12, readCount: 1,
  ackCount: 0, readByMe: false, ackByMe: false,
};

describe('PzMessages', () => {
  let fixture: ComponentFixture<PzMessages>;
  let http: HttpTestingController;

  async function setup(role: string) {
    await TestBed.configureTestingModule({
      imports: [PzMessages],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).updateUser({
      id: 1, gymId: 1, role, firstName: 'Admin', lastName: 'User',
      email: 'a@p.com', active: true,
    } as any);
    fixture = TestBed.createComponent(PzMessages);
    fixture.detectChanges();
    http.expectOne((r) => r.url === '/api/v1/messages/inbox').flush({ items: [], unread: 0 });
    if (role !== 'MEMBER') {
      http.expectOne((r) => r.url === '/api/v1/messages/sent' && r.method === 'GET').flush([]);
    }
  }

  afterEach(() => {
    fixture.destroy();
    http.verify();
  });

  it('abre un mensaje no leido, marca lectura y confirma recepcion (miembro)', async () => {
    await setup('MEMBER');
    const component = fixture.componentInstance;
    component['load']();
    http.expectOne((r) => r.url === '/api/v1/messages/inbox' && r.method === 'GET')
      .flush({ items: [messageFixture], unread: 1 });
    fixture.detectChanges();

    component['openMessage'](messageFixture);
    const read = http.expectOne('/api/v1/messages/5/read');
    expect(read.request.method).toBe('PATCH');
    read.flush({ ...messageFixture, readByMe: true, readCount: 2 });
    expect(component['selected']()?.readByMe).toBe(true);

    component['ack']({ ...messageFixture, readByMe: true });
    const ack = http.expectOne('/api/v1/messages/5/ack');
    expect(ack.request.method).toBe('PATCH');
    ack.flush({ ...messageFixture, readByMe: true, ackByMe: true, ackCount: 1 });
    expect(component['selected']()?.ackByMe).toBe(true);
  });

  it('permite al personal enviar mensajes a una audiencia', async () => {
    await setup('ADMIN');
    const component = fixture.componentInstance;
    component['form'].set({ audienceType: 'ROLE', targetRole: 'MEMBER', title: 'Aviso', body: 'Contenido', sendNotification: true });
    component['submit']();
    const req = http.expectOne('/api/v1/messages');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toMatchObject({ audienceType: 'ROLE', targetRole: 'MEMBER' });
    req.flush({ ...messageFixture, id: 10, recipientCount: 4 });
    expect(component['sent']()).toHaveLength(1);
    expect(component['compose']()).toBe(false);
  });
});
