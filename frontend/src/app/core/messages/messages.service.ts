import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import { InternalMessage, MessageInbox, MessageRecipient, SendMessageRequest } from './messages.models';

@Injectable({ providedIn: 'root' })
export class MessagesService {
  private readonly api = inject(ApiService);

  inbox(unread = false, limit = 50): Observable<MessageInbox> {
    return this.api.get<MessageInbox>('messages/inbox', { unread, limit });
  }

  unreadCount(): Observable<{ unread: number }> {
    return this.api.get<{ unread: number }>('messages/unread-count');
  }

  sent(limit = 50): Observable<InternalMessage[]> {
    return this.api.get<InternalMessage[]>('messages/sent', { limit });
  }

  get(id: number): Observable<InternalMessage> {
    return this.api.get<InternalMessage>(`messages/${id}`);
  }

  recipients(id: number): Observable<MessageRecipient[]> {
    return this.api.get<MessageRecipient[]>(`messages/${id}/recipients`);
  }

  send(request: SendMessageRequest): Observable<InternalMessage> {
    return this.api.post<InternalMessage>('messages', request);
  }

  markRead(id: number): Observable<InternalMessage> {
    return this.api.patch<InternalMessage>(`messages/${id}/read`, {});
  }

  ack(id: number): Observable<InternalMessage> {
    return this.api.patch<InternalMessage>(`messages/${id}/ack`, {});
  }
}
