import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize, forkJoin, map } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import { AuthService } from '../../core/auth/auth.service';
import { InternalMessage, SendMessageRequest } from '../../core/messages/messages.models';
import { MessagesService } from '../../core/messages/messages.service';
import { ToastService } from '../../core/ui/toast.service';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-messages',
  imports: [CommonModule, FormsModule, PzCard, PzButton, PzEmptyState],
  templateUrl: './pz-messages.html',
  styleUrl: './pz-messages.scss',
})
export class PzMessages implements OnInit {
  private readonly api = inject(MessagesService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  protected readonly isStaff = this.auth.isStaff;
  protected readonly loading = signal(true);
  protected readonly sending = signal(false);
  protected readonly inbox = signal<InternalMessage[]>([]);
  protected readonly sent = signal<InternalMessage[]>([]);
  protected readonly selected = signal<InternalMessage | null>(null);
  protected readonly compose = signal(false);
  protected readonly form = signal<SendMessageRequest>({
    audienceType: 'ALL',
    title: '',
    body: '',
    link: '',
    attachmentUrl: '',
    sendNotification: true,
  });
  protected readonly userIdsText = signal('');

  protected setUserIds(value: string): void {
    this.userIdsText.set(value);
    const ids = value.split(',').map((s) => Number(s.trim())).filter((n) => Number.isInteger(n) && n > 0);
    this.form.update((f) => ({ ...f, userIds: ids }));
  }

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    const calls = this.isStaff()
      ? forkJoin({ inbox: this.api.inbox(), sent: this.api.sent() })
      : this.api.inbox().pipe(map((inbox) => ({ inbox, sent: [] as InternalMessage[] })));
    calls.pipe(finalize(() => this.loading.set(false))).subscribe({
      next: ({ inbox, sent }) => {
        this.inbox.set(inbox.items);
        this.sent.set(sent ?? []);
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected openMessage(message: InternalMessage): void {
    this.selected.set(message);
    if (!message.readByMe) {
      this.api.markRead(message.id).subscribe({
        next: (updated) => {
          this.inbox.update((list) => list.map((m) => m.id === updated.id ? updated : m));
          this.selected.set(updated);
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
    }
  }

  protected ack(message: InternalMessage): void {
    this.api.ack(message.id).subscribe({
      next: (updated) => {
        this.inbox.update((list) => list.map((m) => m.id === updated.id ? updated : m));
        this.sent.update((list) => list.map((m) => m.id === updated.id ? updated : m));
        this.selected.set(updated);
        this.toast.success('Mensaje confirmado');
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected submit(): void {
    const payload = this.form();
    if (!payload.title.trim() || !payload.body.trim()) {
      this.toast.error('Título y contenido son obligatorios');
      return;
    }
    this.sending.set(true);
    this.api.send({
      ...payload,
      title: payload.title.trim(),
      body: payload.body.trim(),
      link: payload.link?.trim() || undefined,
      attachmentUrl: payload.attachmentUrl?.trim() || undefined,
    }).pipe(finalize(() => this.sending.set(false))).subscribe({
      next: (created) => {
        this.sent.update((list) => [created, ...list]);
        this.form.set({ audienceType: 'ALL', title: '', body: '', link: '', attachmentUrl: '', sendNotification: true });
        this.userIdsText.set('');
        this.compose.set(false);
        this.toast.success(`Mensaje enviado a ${created.recipientCount} destinatario(s)`);
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }
}
