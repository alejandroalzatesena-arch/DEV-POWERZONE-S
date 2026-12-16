import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe } from '@angular/common';
import { finalize, forkJoin, of } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import { AuthService } from '../../core/auth/auth.service';
import { AccessService } from '../../core/access/access.service';
import { AttendanceSession, Occupancy, OccupancyAggregates, OccupancyPoint, occupancyLabel, occupancyTone } from '../../core/access/access.models';
import { ToastService } from '../../core/ui/toast.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-attendance',
  imports: [FormsModule, DatePipe, PzCard, PzButton, PzBadge, PzEmptyState],
  templateUrl: './pz-attendance.html',
  styleUrl: './pz-attendance.scss',
})
export class PzAttendance implements OnInit {
  private readonly access = inject(AccessService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  protected readonly isStaff = this.auth.isStaff;
  protected readonly loading = signal(false);
  protected readonly sessions = signal<AttendanceSession[]>([]);
  protected readonly occupancy = signal<Occupancy | null>(null);
  protected readonly history = signal<OccupancyPoint[]>([]);
  protected readonly aggregates = signal<OccupancyAggregates | null>(null);
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly granularity = signal<'hour' | 'day'>('hour');
  protected readonly reconciling = signal(false);

  protected readonly occupancyTone = computed(() => occupancyTone(this.occupancy()?.level));
  protected readonly occupancyLabel = computed(() => occupancyLabel(this.occupancy()?.level));
  protected readonly maxHistory = computed(() => Math.max(1, ...this.history().map((p) => p.occupancy)));
  protected readonly averageLabel = computed(() => {
    const aggregates = this.aggregates();
    return aggregates ? aggregates.averageOccupancy.toFixed(1) : '—';
  });

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    const from = this.from() ? new Date(this.from()).toISOString() : undefined;
    const to = this.to() ? new Date(this.to()).toISOString() : undefined;
    const requests = {
      sessions: this.access.attendance({ from, to, limit: 100 }),
      occupancy: this.access.occupancy(),
      history: this.isStaff() ? this.access.occupancyHistory(from, to) : of([]),
      aggregates: this.isStaff()
        ? this.access.occupancyAggregates({ from, to, granularity: this.granularity() })
        : of(null),
    };
    forkJoin(requests)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: ({ sessions, occupancy, history, aggregates }) => {
          this.sessions.set(sessions);
          this.occupancy.set(occupancy);
          this.history.set(history);
          this.aggregates.set(aggregates);
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  /**
   * Reconciliacion manual del aforo. Cierra las sesiones abiertas con mas de
   * 12 horas y deja la accion auditada en el backend.
   */
  protected reconcile(): void {
    if (!this.isStaff() || this.reconciling()) return;
    const confirmed = window.confirm(
      'Se cerraran las sesiones abiertas con mas de 12 horas. ¿Continuar?',
    );
    if (!confirmed) return;

    this.reconciling.set(true);
    this.access
      .reconcileOccupancy()
      .pipe(finalize(() => this.reconciling.set(false)))
      .subscribe({
        next: (result) => {
          this.occupancy.set(result.occupancy);
          this.toast.success(
            `Aforo reconciliado. Sesiones cerradas: ${result.closedSessions}.`,
          );
          this.load();
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  protected formatMinutes(minutes: number | null): string {
    if (minutes == null) return 'En curso';
    const h = Math.floor(minutes / 60);
    const m = minutes % 60;
    return h > 0 ? `${h} h ${m} min` : `${m} min`;
  }
}
