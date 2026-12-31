import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { TokenService } from '../../core/auth/token.service';
import { PzShell } from './pz-shell';

class FakeWebSocket {
  static instances: FakeWebSocket[] = [];
  onopen: (() => void) | null = null;
  onclose: (() => void) | null = null;
  onerror: (() => void) | null = null;
  onmessage: ((e: MessageEvent<string>) => void) | null = null;
  closed = false;
  constructor(readonly url: string) {
    FakeWebSocket.instances.push(this);
  }
  close(): void {
    this.closed = true;
    this.onclose?.();
  }
  emit(data: unknown): void {
    this.onmessage?.({ data: JSON.stringify(data) } as MessageEvent<string>);
  }
}

describe('PzShell (notificaciones y mensajeria)', () => {
  let fixture: ComponentFixture<PzShell>;
  let http: HttpTestingController;
  const originalWebSocket = globalThis.WebSocket;

  beforeEach(async () => {
    FakeWebSocket.instances = [];
    (globalThis as any).WebSocket = FakeWebSocket;
    await TestBed.configureTestingModule({
      imports: [PzShell],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(TokenService).set('jwt-de-prueba');
    TestBed.inject(AuthService).updateUser({
      id: 1, gymId: 1, role: 'MEMBER', firstName: 'Ana', lastName: 'Lu',
      email: 'a@p.com', active: true,
    } as any);
    fixture = TestBed.createComponent(PzShell);
    fixture.detectChanges();
    http.expectOne('/api/v1/notifications/unread-count').flush({ unread: 2 });
    http.expectOne('/api/v1/messages/unread-count').flush({ unread: 1 });
    fixture.detectChanges();
  });

  afterEach(() => {
    fixture.destroy();
    http.verify();
    (globalThis as any).WebSocket = originalWebSocket;
  });

  it('muestra badges y enlaces de notificaciones y mensajes en la barra superior', () => {
    const links = fixture.nativeElement.querySelectorAll('.pz-topbar__badge-link');
    expect(links.length).toBe(2);
    expect(links[0].textContent).toContain('1');
    expect(links[1].textContent).toContain('2');
    const navPaths = fixture.componentInstance['visibleNavItems']().map((i: { path: string }) => i.path);
    expect(navPaths).toContain('/app/notifications');
    expect(navPaths).toContain('/app/messages');
  });

  it('conecta WebSocket con el token y refresca badges al recibir una notificacion', () => {
    expect(FakeWebSocket.instances).toHaveLength(1);
    expect(FakeWebSocket.instances[0].url).toContain('/ws/notifications?token=jwt-de-prueba');

    FakeWebSocket.instances[0].emit({
      type: 'notification',
      notification: { id: 1, title: 'Aviso', body: 'Nuevo', link: null, eventType: 'GENERAL' },
    });
    http.expectOne('/api/v1/notifications/unread-count').flush({ unread: 3 });
    http.expectOne('/api/v1/messages/unread-count').flush({ unread: 1 });
    expect(fixture.componentInstance['unreadNotifications']()).toBe(3);
  });

  it('cierra el WebSocket al destruir el shell', () => {
    const socket = FakeWebSocket.instances[0];
    fixture.destroy();
    expect(socket.closed).toBe(true);
  });
});
