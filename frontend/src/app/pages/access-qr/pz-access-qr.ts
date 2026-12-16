import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { finalize } from 'rxjs';
import QRCode from 'qrcode';
import { ApiError } from '../../core/api/api-error';
import { AccessService } from '../../core/access/access.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-access-qr',
  imports: [PzCard, PzButton, PzBadge, PzEmptyState],
  templateUrl: './pz-access-qr.html',
  styleUrl: './pz-access-qr.scss',
})
export class PzAccessQr implements OnInit, OnDestroy {
  private readonly access = inject(AccessService);

  protected readonly loading = signal(false);
  protected readonly token = signal<string | null>(null);
  protected readonly qrDataUrl = signal<string | null>(null);
  protected readonly expiresAt = signal<Date | null>(null);
  protected readonly secondsLeft = signal(0);
  protected readonly error = signal('');
  protected readonly now = signal(Date.now());

  private refreshTimer: ReturnType<typeof setTimeout> | null = null;
  private tickTimer: ReturnType<typeof setInterval> | null = null;

  protected readonly expired = computed(() => this.secondsLeft() <= 0 && !!this.token());
  protected readonly statusLabel = computed(() => {
    if (!this.token()) return 'Sin generar';
    if (this.secondsLeft() <= 0) return 'Expirado';
    if (this.secondsLeft() <= 10) return 'Por expirar';
    return 'Activo';
  });
  protected readonly statusTone = computed<'success' | 'warning' | 'danger' | 'neutral'>(() => {
    if (!this.token()) return 'neutral';
    if (this.secondsLeft() <= 0) return 'danger';
    if (this.secondsLeft() <= 10) return 'warning';
    return 'success';
  });

  ngOnInit(): void {
    this.generate();
    this.tickTimer = setInterval(() => this.tick(), 1000);
  }

  ngOnDestroy(): void {
    if (this.refreshTimer) clearTimeout(this.refreshTimer);
    if (this.tickTimer) clearInterval(this.tickTimer);
  }

  protected generate(): void {
    if (this.loading()) return;
    this.loading.set(true);
    this.error.set('');
    this.access
      .myQr()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: async (response) => {
          this.token.set(response.token);
          const expires = new Date(response.expiresAt);
          this.expiresAt.set(expires);
          this.tick();
          try {
            const url = await QRCode.toDataURL(response.token, {
              width: 320,
              margin: 1,
              errorCorrectionLevel: 'M',
              color: { dark: '#f7f0e7', light: '#1b1714' },
            });
            this.qrDataUrl.set(url);
          } catch {
            this.qrDataUrl.set(null);
            this.error.set('No se pudo renderizar el QR en pantalla.');
          }
          this.scheduleRefresh(expires);
        },
        error: (e: unknown) => {
          this.error.set(ApiError.from(e).message);
          this.token.set(null);
          this.qrDataUrl.set(null);
        },
      });
  }

  private scheduleRefresh(expires: Date): void {
    if (this.refreshTimer) clearTimeout(this.refreshTimer);
    const ms = Math.max(0, expires.getTime() - Date.now() - 2000);
    this.refreshTimer = setTimeout(() => this.generate(), ms);
  }

  private tick(): void {
    const expires = this.expiresAt();
    if (!expires) {
      this.secondsLeft.set(0);
      return;
    }
    const left = Math.max(0, Math.ceil((expires.getTime() - Date.now()) / 1000));
    this.secondsLeft.set(left);
  }
}
