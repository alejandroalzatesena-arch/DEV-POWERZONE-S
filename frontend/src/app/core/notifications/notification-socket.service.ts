import { Injectable, inject, signal } from '@angular/core';
import { Subject } from 'rxjs';
import { TokenService } from '../auth/token.service';

export interface LiveNotification {
  id: number;
  title: string;
  body: string;
  link: string | null;
  eventType: string;
}

/**
 * Canal WebSocket `/ws/notifications` para refrescar el centro y el badge en
 * tiempo real. El token se envia en la query del handshake porque los
 * WebSocket del navegador no admiten cabeceras personalizadas.
 */
@Injectable({ providedIn: 'root' })
export class NotificationSocketService {
  private readonly tokens = inject(TokenService);
  private socket: WebSocket | null = null;

  readonly connected = signal(false);
  readonly liveEvent = signal(0);
  readonly latest = signal<LiveNotification | null>(null);
  readonly events$ = new Subject<LiveNotification>();

  connect(): void {
    const token = this.tokens.accessToken();
    if (!token || this.socket || typeof WebSocket === 'undefined') {
      return;
    }
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const url = `${protocol}//${window.location.host}/ws/notifications?token=${encodeURIComponent(token)}`;
    try {
      const socket = new WebSocket(url);
      this.socket = socket;
      socket.onopen = () => this.connected.set(true);
      socket.onclose = () => {
        this.connected.set(false);
        if (this.socket === socket) {
          this.socket = null;
        }
      };
      socket.onerror = () => socket.close();
      socket.onmessage = (event: MessageEvent<string>) => {
        try {
          const data = JSON.parse(event.data) as { type?: string; notification?: LiveNotification };
          if (data.type !== 'notification' || !data.notification) {
            return;
          }
          const notification = data.notification;
          this.latest.set(notification);
          this.liveEvent.update((n) => n + 1);
          this.events$.next(notification);
          void this.cacheForServiceWorker(notification);
        } catch {
          // mensaje no valido, se ignora
        }
      };
    } catch {
      this.connected.set(false);
    }
  }

  disconnect(): void {
    if (this.socket) {
      const socket = this.socket;
      this.socket = null;
      socket.close();
      this.connected.set(false);
    }
  }

  /** Guarda el ultimo aviso para que el service worker muestre su texto en el push "tickle". */
  private async cacheForServiceWorker(notification: LiveNotification): Promise<void> {
    if (typeof caches === 'undefined') {
      return;
    }
    try {
      const cache = await caches.open('pz-push-cache');
      await cache.put('latest', new Response(JSON.stringify({
        title: notification.title,
        body: notification.body,
        url: notification.link ?? '/app/notifications',
      }), { headers: { 'Content-Type': 'application/json' } }));
    } catch {
      // Cache Storage no disponible
    }
  }
}
