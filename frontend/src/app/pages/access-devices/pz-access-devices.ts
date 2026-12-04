import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { finalize } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import { AccessDevice } from '../../core/access/access.models';
import { AccessService } from '../../core/access/access.service';
import { ToastService } from '../../core/ui/toast.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-access-devices',
  imports: [FormsModule, DatePipe, PzCard, PzButton, PzBadge, PzEmptyState],
  templateUrl: './pz-access-devices.html',
  styleUrl: './pz-access-devices.scss',
})
export class PzAccessDevices implements OnInit {
  private readonly access = inject(AccessService);
  private readonly toast = inject(ToastService);

  protected readonly devices = signal<AccessDevice[]>([]);
  protected readonly loading = signal(false);
  protected readonly saving = signal(false);
  protected readonly busyId = signal<number | null>(null);
  protected readonly error = signal('');
  protected readonly name = signal('');
  protected readonly code = signal('');

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.access
      .devices()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (rows) => this.devices.set(rows),
        error: (e: unknown) => this.error.set(ApiError.from(e).message),
      });
  }

  protected create(): void {
    if (!this.name().trim() || !this.code().trim() || this.saving()) {
      this.error.set('Nombre y codigo son obligatorios.');
      return;
    }
    this.saving.set(true);
    this.error.set('');
    this.access
      .createDevice(this.name().trim(), this.code().trim())
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: () => {
          this.name.set('');
          this.code.set('');
          this.toast.success('Dispositivo registrado.');
          this.load();
        },
        error: (e: unknown) => this.error.set(ApiError.from(e).message),
      });
  }

  protected toggle(device: AccessDevice): void {
    this.busyId.set(device.id);
    this.access
      .setDeviceActive(device.id, !device.active)
      .pipe(finalize(() => this.busyId.set(null)))
      .subscribe({
        next: (updated) => {
          this.devices.update((rows) => rows.map((row) => (row.id === updated.id ? updated : row)));
          this.toast.success(updated.active ? 'Dispositivo activado.' : 'Dispositivo desactivado.');
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }
}
