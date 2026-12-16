import { Component, OnDestroy, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { finalize } from 'rxjs';
import { BrowserQRCodeReader, IScannerControls } from '@zxing/browser';
import { ApiError } from '../../core/api/api-error';
import { AccessService } from '../../core/access/access.service';
import { AccessAttempt, AccessDecision, occupancyLabel, occupancyTone } from '../../core/access/access.models';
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

  protected readonly occupancy = computed(() => this.decision()?.occupancy ?? null);
  protected readonly occupancyTone = computed(() => occupancyTone(this.occupancy()?.level));
  protected readonly occupancyLabel = computed(() => occupancyLabel(this.occupancy()?.level));

  constructor() {
    this.loadAttempts();
    void this.startScanner();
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

  protected validate(token: string): void {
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
