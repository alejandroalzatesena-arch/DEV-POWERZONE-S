import { CommonModule } from '@angular/common';
import { Component, DestroyRef, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { BrowserQRCodeReader, IScannerControls } from '@zxing/browser';
import QRCode from 'qrcode';
import { forkJoin, finalize } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import { AuthService } from '../../core/auth/auth.service';
import {
  EQUIPMENT_STATUS_LABELS,
  EQUIPMENT_STATUS_TONES,
  EQUIPMENT_TYPE_LABELS,
  Equipment,
  EquipmentGuide,
  EquipmentStatus,
  EquipmentType,
  MaintenanceAlert,
  MaintenanceLog,
} from '../../core/inventory/inventory.models';
import { InventoryService } from '../../core/inventory/inventory.service';
import { ToastService } from '../../core/ui/toast.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

type InventoryTab = 'equipment' | 'alerts' | 'guide';

@Component({
  selector: 'pz-inventory',
  imports: [CommonModule, ReactiveFormsModule, PzCard, PzButton, PzBadge, PzEmptyState],
  templateUrl: './pz-inventory.html',
  styleUrl: './pz-inventory.scss',
})
export class PzInventory implements OnInit, OnDestroy {
  private readonly api = inject(InventoryService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  private readonly fb = inject(FormBuilder);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly scanning = signal(false);
  protected readonly cameraError = signal('');
  protected readonly equipment = signal<Equipment[]>([]);
  protected readonly alerts = signal<MaintenanceAlert[]>([]);
  protected readonly selectedId = signal<number | null>(null);
  protected readonly maintenance = signal<MaintenanceLog[]>([]);
  protected readonly guide = signal<EquipmentGuide | null>(null);
  protected readonly qrDataUrl = signal<string | null>(null);
  protected readonly activeTab = signal<InventoryTab>('equipment');
  protected readonly filterQ = signal('');
  protected readonly filterStatus = signal('');
  protected readonly filterType = signal('');
  protected readonly canWrite = computed(() => {
    const role = this.auth.user()?.role;
    return role === 'ADMIN' || role === 'SUPER_ADMIN';
  });
  protected readonly typeLabels = EQUIPMENT_TYPE_LABELS;
  protected readonly statusLabels = EQUIPMENT_STATUS_LABELS;
  protected readonly statusTones = EQUIPMENT_STATUS_TONES;
  protected readonly selected = computed(
    () => this.equipment().find((e) => e.id === this.selectedId()) ?? null,
  );

  protected readonly equipmentForm = this.fb.nonNullable.group({
    code: ['', [Validators.required, Validators.maxLength(32)]],
    name: ['', [Validators.required, Validators.maxLength(120)]],
    type: ['STRENGTH' as EquipmentType],
    location: ['', [Validators.required, Validators.maxLength(120)]],
    status: ['OPERATIVE' as EquipmentStatus],
    nextMaintenanceDate: [''],
    notes: [''],
  });

  protected readonly maintenanceForm = this.fb.nonNullable.group({
    technician: ['', [Validators.required, Validators.maxLength(120)]],
    description: ['', [Validators.required, Validators.maxLength(2000)]],
    cost: [0],
    status: ['OPERATIVE' as EquipmentStatus],
    nextMaintenanceDate: [''],
  });

  protected readonly guideForm = this.fb.nonNullable.group({
    instructions: ['', [Validators.required]],
    settingsRecommended: [''],
    safetyTips: ['', [Validators.required]],
    commonMistakes: [''],
    videoUrl: [''],
    status: ['PUBLISHED' as 'DRAFT' | 'PUBLISHED'],
    exerciseIds: [''],
  });

  private scanner: BrowserQRCodeReader | null = null;
  private controls: IScannerControls | null = null;
  private lastScan = '';

  ngOnInit(): void {
    this.load();
  }

  ngOnDestroy(): void {
    this.stopScanner();
  }

  protected load(): void {
    this.loading.set(true);
    forkJoin({
      equipment: this.api.list({
        q: this.filterQ() || undefined,
        status: this.filterStatus() || undefined,
        type: this.filterType() || undefined,
      }),
      alerts: this.api.alerts(7),
    })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: ({ equipment, alerts }) => {
          this.equipment.set(equipment);
          this.alerts.set(alerts);
          const current = this.selectedId();
          if (current && !equipment.some((e) => e.id === current)) {
            this.selectedId.set(null);
            this.maintenance.set([]);
            this.guide.set(null);
            this.qrDataUrl.set(null);
          } else if (!current && equipment.length > 0) {
            this.select(equipment[0].id);
          } else if (current) {
            this.loadDetails(current);
          }
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  protected applyFilters(): void {
    this.load();
  }

  protected clearFilters(): void {
    this.filterQ.set('');
    this.filterStatus.set('');
    this.filterType.set('');
    this.load();
  }

  protected select(id: number): void {
    const changed = this.selectedId() !== id;
    this.selectedId.set(id);
    if (changed) this.loadDetails(id);
    const item = this.equipment().find((e) => e.id === id);
    if (item) void this.renderQr(item);
  }

  private loadDetails(id: number): void {
    this.api.maintenance(id).subscribe({
      next: (logs) => this.maintenance.set(logs),
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
    this.api.guide(id).subscribe({
      next: (g) => {
        this.guide.set(g);
        this.guideForm.patchValue({
          instructions: g.instructions,
          settingsRecommended: g.settingsRecommended ?? '',
          safetyTips: g.safetyTips,
          commonMistakes: g.commonMistakes ?? '',
          videoUrl: g.videoUrl ?? '',
          status: g.status,
          exerciseIds: g.exerciseIds.join(', '),
        });
      },
      error: () => {
        this.guide.set(null);
        this.guideForm.reset({
          instructions: '',
          settingsRecommended: '',
          safetyTips: '',
          commonMistakes: '',
          videoUrl: '',
          status: 'PUBLISHED',
          exerciseIds: '',
        });
      },
    });
  }

  private async renderQr(item: Equipment): Promise<void> {
    this.qrDataUrl.set(null);
    try {
      const url = await QRCode.toDataURL(item.qrPayload, {
        width: 220,
        margin: 1,
        errorCorrectionLevel: 'M',
        color: { dark: '#1b1714', light: '#f7f0e7' },
      });
      if (this.selectedId() === item.id) this.qrDataUrl.set(url);
    } catch {
      this.qrDataUrl.set(null);
    }
  }

  protected setTab(tab: InventoryTab): void {
    this.activeTab.set(tab);
    if (tab === 'guide' && this.selectedId() !== null && !this.guide()) {
      this.loadDetails(this.selectedId()!);
    }
  }

  protected newEquipment(): void {
    this.selectedId.set(null);
    this.qrDataUrl.set(null);
    this.equipmentForm.reset({ code: '', name: '', type: 'STRENGTH', location: '', status: 'OPERATIVE', nextMaintenanceDate: '', notes: '' });
  }

  protected editEquipment(eq: Equipment): void {
    this.equipmentForm.patchValue({
      code: eq.code,
      name: eq.name,
      type: eq.type,
      location: eq.location,
      status: eq.status,
      nextMaintenanceDate: eq.nextMaintenanceDate ?? '',
      notes: eq.notes ?? '',
    });
  }

  protected saveEquipment(): void {
    if (this.equipmentForm.invalid) return;
    this.saving.set(true);
    const id = this.selectedId();
    const raw = this.equipmentForm.getRawValue();
    const request = {
      code: raw.code,
      name: raw.name,
      type: raw.type,
      location: raw.location,
      status: raw.status,
      nextMaintenanceDate: raw.nextMaintenanceDate || null,
      notes: raw.notes || null,
    };
    const op = id ? this.api.update(id, request) : this.api.create(request);
    op.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (created) => {
        this.toast.success(id ? 'Máquina actualizada.' : `Máquina ${created.code} creada con QR.`);
        this.selectedId.set(created.id);
        this.load();
        void this.renderQr(created);
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected removeEquipment(): void {
    const id = this.selectedId();
    if (!id) return;
    this.api.delete(id).subscribe({
      next: () => {
        this.toast.success('Máquina eliminada.');
        this.selectedId.set(null);
        this.load();
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected changeStatus(status: EquipmentStatus): void {
    const id = this.selectedId();
    if (!id) return;
    this.api.updateStatus(id, status).subscribe({
      next: () => {
        this.toast.success('Estado actualizado.');
        this.load();
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected saveMaintenance(): void {
    const id = this.selectedId();
    if (!id || this.maintenanceForm.invalid) return;
    this.saving.set(true);
    const raw = this.maintenanceForm.getRawValue();
    this.api.recordMaintenance(id, {
      technician: raw.technician,
      description: raw.description,
      cost: raw.cost,
      status: raw.status,
      nextMaintenanceDate: raw.nextMaintenanceDate || null,
    })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: () => {
          this.toast.success('Mantenimiento registrado.');
          this.maintenanceForm.reset({ technician: '', description: '', cost: 0, status: 'OPERATIVE', nextMaintenanceDate: '' });
          this.load();
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  protected saveGuide(): void {
    const id = this.selectedId();
    if (!id || this.guideForm.invalid) return;
    this.saving.set(true);
    const raw = this.guideForm.getRawValue();
    const exerciseIds = raw.exerciseIds
      .split(',')
      .map((v) => Number(v.trim()))
      .filter((n) => Number.isInteger(n) && n > 0);
    this.api.saveGuide(id, {
      instructions: raw.instructions,
      settingsRecommended: raw.settingsRecommended || null,
      safetyTips: raw.safetyTips,
      commonMistakes: raw.commonMistakes || null,
      videoUrl: raw.videoUrl || null,
      status: raw.status,
      exerciseIds,
    })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (g) => {
          this.guide.set(g);
          this.toast.success('Guía de uso guardada.');
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  protected async startScanner(): Promise<void> {
    if (this.scanning()) return;
    this.cameraError.set('');
    try {
      this.scanner = new BrowserQRCodeReader();
      this.scanning.set(true);
      this.controls = await this.scanner.decodeFromConstraints(
        { video: { facingMode: { ideal: 'environment' } }, audio: false },
        'pz-inventory-scan-video',
        (result) => {
          if (result) this.handleScan(result.getText());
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
    this.scanner = null;
    this.scanning.set(false);
  }

  protected handleScan(raw: string): void {
    const token = raw.trim();
    if (!token || token === this.lastScan) return;
    this.lastScan = token;
    this.api.byQr(token).subscribe({
      next: (eq) => {
        this.stopScanner();
        this.activeTab.set('equipment');
        this.select(eq.id);
        this.toast.success(`QR leído: ${eq.code} · ${eq.name}`);
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected openAlert(alert: MaintenanceAlert): void {
    this.activeTab.set('equipment');
    this.select(alert.equipmentId);
  }
}
