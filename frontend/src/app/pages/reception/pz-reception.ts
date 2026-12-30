import { Component, HostListener, OnDestroy, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { finalize } from 'rxjs';
import { BrowserQRCodeReader, IScannerControls } from '@zxing/browser';
import { ApiError } from '../../core/api/api-error';
import { AccessService } from '../../core/access/access.service';
import { AccessAttempt, AccessDecision, occupancyLabel, occupancyTone } from '../../core/access/access.models';
import { OfflineAccessService, OfflineAttempt, OfflineSyncResult } from '../../core/access/offline-access.service';
import { AuthService } from '../../core/auth/auth.service';
import { ToastService } from '../../core/ui/toast.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-reception',
  imports: [FormsModule, DatePipe, PzCard, PzButton, PzBadge, PzEmptyState],
  templateUrl: './pz-reception.html',
  styleUrl: './pz-reception.scss',
})
export class PzReception implements OnDestroy {
  private readonly access = inject(AccessService);
  private readonly offline = inject(OfflineAccessService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  private reader: BrowserQRCodeReader | null = null;
  private controls: IScannerControls | null = null;
  private lastToken = '';
  private lastTokenAt = 0;

  protected readonly scanning = signal(false);
  protected readonly validating = signal(false);
  protected readonly cameraError = signal('');
  protected readonly deviceCode = signal(localStorage.getItem('pz-access-device-code') ?? '');
  protected readonly decision = signal<AccessDecision | null>(null);
  protected readonly attempts = signal<AccessAttempt[]>([]);
  protected readonly loadingAttempts = signal(false);
  protected readonly offlineMode = signal(localStorage.getItem('pz-access-offline-mode') === '1');
  protected readonly browserOnline = signal(typeof navigator === 'undefined' ? true : navigator.onLine);
  protected readonly manualToken = signal('');
  protected readonly queued = signal<OfflineAttempt[]>([]);
  protected readonly syncing = signal(false);
  protected readonly lastSync = signal<OfflineSyncResult | null>(null);

  protected readonly gymId = computed(() => this.auth.user()?.gymId ?? 1);
  protected readonly effectiveOffline = computed(() => this.offlineMode() || !this.browserOnline());
  protected readonly occupancy = computed(() => this.decision()?.occupancy ?? null);
  protected readonly occupancyTone = computed(() => occupancyTone(this.occupancy()?.level));
  protected readonly occupancyLabel = computed(() => occupancyLabel(this.occupancy()?.level));

  constructor() {
    this.queued.set(this.offline.pending(this.gymId()));
    this.loadAttempts();
    void this.startScanner();
  }

  @HostListener('window:online')
  protected onOnline(): void {
    this.browserOnline.set(true);
    if (!this.offlineMode() && this.queued().length > 0) {
      this.syncPending();
    }
  }

  @HostListener('window:offline')
  protected onOffline(): void {
    this.browserOnline.set(false);
  }

  ngOnDestroy(): void {
    this.stopScanner();
  }

  protected saveDeviceCode(): void {
    const code = this.deviceCode().trim();
    localStorage.setItem('pz-access-device-code', code);
    this.toast.success(code ? 'Codigo de dispositivo guardado.' : 'Codigo de dispositivo limpiado.');
  }

  protected async startScanner(): Promise<void> {
    if (this.scanning()) return;
    this.cameraError.set('');
    try {
      this.reader = new BrowserQRCodeReader();
      this.scanning.set(true);
      this.controls = await this.reader.decodeFromConstraints(
        { video: { facingMode: { ideal: 'environment' } }, audio: false },
        'pz-scan-video',
        (result) => {
          if (result) {
            this.handleToken(result.getText());
          }
        },
      );
    } catch (e: unknown) {
      this.scanning.set(false);
      this.cameraError.set(ApiError.from(e).message || 'No se pudo acceder a la camara.');
    }
  }

  protected stopScanner(): void {
    this.controls?.stop();
    this.controls = null;
    this.reader = null;
    this.scanning.set(false);
  }

  protected handleToken(token: string): void {
    const clean = token.trim();
    if (!clean || this.validating()) return;
    const now = Date.now();
    if (clean === this.lastToken && now - this.lastTokenAt < 4000) {
      return;
    }
    this.lastToken = clean;
    this.lastTokenAt = now;
    this.validate(clean);
  }

  protected toggleOfflineMode(): void {
    const next = !this.offlineMode();
    this.offlineMode.set(next);
    localStorage.setItem('pz-access-offline-mode', next ? '1' : '0');
    this.toast.success(next ? 'Modo offline activado: los escaneos se guardarán localmente.' : 'Modo online activado.');
    if (!next && this.queued().length > 0) {
      this.syncPending();
    }
  }

  protected validateManual(): void {
    const clean = this.manualToken().trim();
    if (!clean) {
      this.toast.error('Ingresa el contenido del codigo QR.');
      return;
    }
    this.handleToken(clean);
    this.manualToken.set('');
  }

  protected validate(token: string): void {
    if (this.effectiveOffline()) {
      this.queueOffline(token);
      return;
    }
    this.validating.set(true);
    this.access
      .validate(token, this.deviceCode())
      .pipe(finalize(() => this.validating.set(false)))
      .subscribe({
        next: (decision) => {
          this.decision.set(decision);
          this.loadAttempts();
        },
        error: (e: unknown) => {
          const err = ApiError.from(e);
          this.decision.set({
            allowed: false,
            result: 'DENY',
            reason: err.code || 'ERROR',
            message: err.message,
            userId: null,
            memberName: null,
            membershipState: null,
            attendanceState: null,
            attendanceSince: null,
            occupancy: this.decision()?.occupancy ?? null,
          });
        },
      });
  }

  private queueOffline(token: string): void {
    this.offline.enqueue(this.gymId(), token, this.deviceCode());
    this.queued.set(this.offline.pending(this.gymId()));
    this.decision.set({
      allowed: false,
      result: 'DENY',
      reason: 'OFFLINE_QUEUED',
      message: 'Sin conexión: intento guardado localmente. Se validará al sincronizar.',
      userId: null,
      memberName: null,
      membershipState: null,
      attendanceState: null,
      attendanceSince: null,
      occupancy: this.decision()?.occupancy ?? null,
    });
  }

  protected syncPending(): void {
    const items = this.offline.pending(this.gymId());
    if (items.length === 0 || this.syncing() || this.effectiveOffline()) {
      return;
    }
    this.syncing.set(true);
    this.offline
      .sync(this.gymId(), items)
      .pipe(finalize(() => this.syncing.set(false)))
      .subscribe({
        next: (result) => {
          this.offline.removeSynced(this.gymId(), result.items.map((i) => i.clientId));
          this.queued.set(this.offline.pending(this.gymId()));
          this.lastSync.set(result);
          this.toast.success(`Sincronizados ${result.received} intentos (${result.allowed} permitidos, ${result.denied} denegados).`);
          this.loadAttempts();
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  protected discardPending(): void {
    this.offline.clear(this.gymId());
    this.queued.set([]);
    this.lastSync.set(null);
    this.toast.success('Cola offline descartada.');
  }

  protected loadAttempts(): void {
    this.loadingAttempts.set(true);
    this.access
      .attempts({ limit: 12 })
      .pipe(finalize(() => this.loadingAttempts.set(false)))
      .subscribe({
        next: (rows) => this.attempts.set(rows),
        error: () => this.attempts.set([]),
      });
  }

  protected stateLabel(decision: AccessDecision | null): string {
    if (!decision) return 'Esperando escaneo';
    if (decision.reason === 'OFFLINE_QUEUED') return 'Guardado sin conexión';
    if (decision.allowed && decision.attendanceState === 'CHECK_IN') return 'Entrada registrada';
    if (decision.allowed && decision.attendanceState === 'CHECK_OUT') return 'Salida registrada';
    return 'Acceso denegado';
  }

  protected reasonLabel(reason: string | null | undefined): string {
    switch (reason) {
      case 'CHECK_IN':
        return 'Entrada';
      case 'CHECK_OUT':
        return 'Salida';
      case 'QR_ALREADY_USED':
        return 'QR ya usado';
      case 'QR_EXPIRED':
        return 'QR expirado';
      case 'INVALID_QR':
        return 'QR invalido';
      case 'MEMBERSHIP_INACTIVE':
        return 'Membresia inactiva';
      case 'CREDENTIAL_REVOKED':
        return 'Credencial revocada';
      case 'OCCUPANCY_FULL':
        return 'Aforo completo';
      case 'DEVICE_NOT_REGISTERED':
        return 'Dispositivo no registrado';
      case 'QR_WRONG_GYM':
        return 'Otra sede';
      default:
        return reason || 'Sin detalle';
    }
  }
}
