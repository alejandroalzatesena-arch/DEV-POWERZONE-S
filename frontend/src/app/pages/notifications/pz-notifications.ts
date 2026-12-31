import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { finalize, firstValueFrom, forkJoin } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import { AuthService } from '../../core/auth/auth.service';
import { AppNotification, NOTIFICATION_EVENT_TYPES, NotificationPreference } from '../../core/notifications/notifications.models';
import { NotificationsService } from '../../core/notifications/notifications.service';
import { ToastService } from '../../core/ui/toast.service';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-notifications',
  imports: [CommonModule, PzCard, PzButton, PzEmptyState],
  templateUrl: './pz-notifications.html',
  styleUrl: './pz-notifications.scss',
})
export class PzNotifications implements OnInit {
  private readonly api = inject(NotificationsService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  protected readonly eventTypes = NOTIFICATION_EVENT_TYPES;
  protected readonly channels: NotificationPreference['channel'][] = ['IN_APP', 'PUSH', 'EMAIL'];
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly items = signal<AppNotification[]>([]);
  protected readonly unread = signal(0);
  protected readonly preferences = signal<NotificationPreference[]>([]);
  protected readonly pushEnabled = signal(false);
  protected readonly pushSupported = typeof window !== 'undefined' && 'serviceWorker' in navigator && 'PushManager' in window;

  protected readonly isStaff = this.auth.isStaff;

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    forkJoin({
      inbox: this.api.list(),
      preferences: this.api.preferences(),
    }).pipe(finalize(() => this.loading.set(false))).subscribe({
      next: ({ inbox, preferences }) => {
        this.items.set(inbox.items);
        this.unread.set(inbox.unread);
        this.preferences.set(preferences);
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected togglePreference(eventType: string, channel: NotificationPreference['channel'], enabled: boolean): void {
    this.api.savePreference({ eventType, channel, enabled }).subscribe({
      next: (pref) => {
        this.preferences.update((list) => [...list.filter((p) => !(p.eventType === pref.eventType && p.channel === pref.channel)), pref]);
        this.toast.success('Preferencia actualizada');
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected isEnabled(eventType: string, channel: NotificationPreference['channel']): boolean {
    return this.preferences().find((p) => p.eventType === eventType && p.channel === channel)?.enabled ?? true;
  }

  protected markRead(id: number): void {
    this.api.markRead(id).subscribe({
      next: () => {
        this.items.update((list) => list.map((n) => n.id === id ? { ...n, readAt: n.readAt ?? new Date().toISOString() } : n));
        this.unread.update((count) => Math.max(0, count - 1));
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected markAllRead(): void {
    this.api.markAllRead().subscribe({
      next: ({ updated }) => {
        if (updated > 0) {
          this.items.update((list) => list.map((n) => ({ ...n, readAt: n.readAt ?? new Date().toISOString() })));
          this.unread.set(0);
        }
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  /** Registra el service worker y suscribe al navegador con clave VAPID del backend. */
  protected async enablePush(): Promise<void> {
    if (!this.pushSupported) {
      this.toast.error('Este navegador no admite notificaciones push');
      return;
    }
    this.saving.set(true);
    try {
      const { publicKey } = await firstValueFrom(this.api.vapidPublicKey());
      const registration = await navigator.serviceWorker.register('/push-sw.js');
      const subscription = await registration.pushManager.subscribe({
        userVisibleOnly: true,
        applicationServerKey: urlBase64ToUint8Array(publicKey),
      });
      const json = subscription.toJSON();
      await firstValueFrom(this.api.subscribePush({
        endpoint: json.endpoint ?? '',
        p256dh: json.keys?.['p256dh'] ?? '',
        auth: json.keys?.['auth'] ?? '',
        userAgent: navigator.userAgent.slice(0, 255),
      }));
      this.pushEnabled.set(true);
      this.toast.success('Notificaciones push activadas');
    } catch (e: unknown) {
      this.toast.error(ApiError.from(e).message);
    } finally {
      this.saving.set(false);
    }
  }
}

function urlBase64ToUint8Array(base64String: string): Uint8Array<ArrayBuffer> {
  const padding = '='.repeat((4 - (base64String.length % 4)) % 4);
  const base64 = (base64String + padding).replace(/-/g, '+').replace(/_/g, '/');
  const raw = atob(base64);
  const output = new Uint8Array(new ArrayBuffer(raw.length));
  for (let i = 0; i < raw.length; i++) {
    output[i] = raw.charCodeAt(i);
  }
  return output;
}
