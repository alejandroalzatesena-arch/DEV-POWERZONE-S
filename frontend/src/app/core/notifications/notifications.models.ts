export interface AppNotification {
  id: number;
  eventType: string;
  category: string;
  title: string;
  body: string;
  link: string | null;
  createdAt: string;
  readAt: string | null;
}

export interface NotificationsInbox {
  items: AppNotification[];
  unread: number;
}

export interface NotificationPreference {
  id: number;
  eventType: string;
  channel: 'IN_APP' | 'PUSH' | 'EMAIL';
  enabled: boolean;
}

export interface DeliveryLog {
  id: number;
  notificationId: number;
  userId: number;
  channel: string;
  status: string;
  detail: string | null;
  createdAt: string;
}

export interface NotificationTemplate {
  id: number;
  code: string;
  kind: 'NOTIFICATION' | 'MESSAGE';
  title: string;
  body: string;
  active: boolean;
}

export const NOTIFICATION_EVENT_TYPES = [
  'BOOKING_CONFIRMED',
  'BOOKING_REMINDER',
  'CLASS_UPDATED',
  'CLASS_CANCELLED',
  'SPOT_ASSIGNED',
  'WAITLIST_EXPIRED',
  'PAYMENT',
  'ROUTINE',
  'PROMOTION',
  'INTERNAL_MESSAGE',
  'OCCUPANCY_ALERT',
  'GENERAL',
] as const;
