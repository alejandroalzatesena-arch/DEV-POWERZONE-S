import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import {
  AppNotification,
  DeliveryLog,
  NotificationPreference,
  NotificationTemplate,
  NotificationsInbox,
} from './notifications.models';

@Injectable({ providedIn: 'root' })
export class NotificationsService {
  private readonly api = inject(ApiService);

  list(limit = 50): Observable<NotificationsInbox> {
    return this.api.get<NotificationsInbox>('notifications', { limit });
  }

  unreadCount(): Observable<{ unread: number }> {
    return this.api.get<{ unread: number }>('notifications/unread-count');
  }

  markRead(id: number): Observable<AppNotification> {
    return this.api.patch<AppNotification>(`notifications/${id}/read`, {});
  }

  markAllRead(): Observable<{ updated: number }> {
    return this.api.patch<{ updated: number }>('notifications/read-all', {});
  }

  preferences(): Observable<NotificationPreference[]> {
    return this.api.get<NotificationPreference[]>('notifications/preferences');
  }

  savePreference(pref: Pick<NotificationPreference, 'eventType' | 'channel' | 'enabled'>): Observable<NotificationPreference> {
    return this.api.put<NotificationPreference>('notifications/preferences', pref);
  }

  vapidPublicKey(): Observable<{ publicKey: string }> {
    return this.api.get<{ publicKey: string }>('notifications/vapid-public-key');
  }

  subscribePush(subscription: { endpoint: string; p256dh: string; auth: string; userAgent?: string }): Observable<unknown> {
    return this.api.post('notifications/push-subscriptions', subscription);
  }

  unsubscribePush(endpoint: string): Observable<unknown> {
    return this.api.delete(`notifications/push-subscriptions?endpoint=${encodeURIComponent(endpoint)}`);
  }

  deliveries(limit = 100): Observable<DeliveryLog[]> {
    return this.api.get<DeliveryLog[]>('notifications/deliveries', { limit });
  }

  publish(payload: {
    eventType?: string;
    category?: string;
    title: string;
    body: string;
    link?: string;
    audienceType: string;
    targetRole?: string;
    userIds?: number[];
  }): Observable<{ recipients: number }> {
    return this.api.post<{ recipients: number }>('notifications/publish', payload);
  }

  templates(kind?: string): Observable<NotificationTemplate[]> {
    return this.api.get<NotificationTemplate[]>('notifications/templates', kind ? { kind } : undefined);
  }

  saveTemplate(template: { code: string; kind: string; title: string; body: string; active?: boolean }): Observable<NotificationTemplate> {
    return this.api.post<NotificationTemplate>('notifications/templates', template);
  }
}
