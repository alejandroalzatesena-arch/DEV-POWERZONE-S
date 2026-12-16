import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DecimalPipe } from '@angular/common';
import { finalize, forkJoin } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import { AdminKpiResponse } from '../../core/admin/admin.models';
import { AdminService } from '../../core/admin/admin.service';
import { RevenueReportRow, RoutineUsageRow, UserReportRow } from '../../core/reports/report.models';
import { ReportsService } from '../../core/reports/reports.service';
import { ToastService } from '../../core/ui/toast.service';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';

@Component({
  selector: 'pz-reports',
  imports: [FormsModule, DecimalPipe, PzButton, PzCard],
  templateUrl: './pz-reports.html',
  styleUrl: './pz-reports.scss',
})
export class PzReports implements OnInit {
  private readonly reports = inject(ReportsService);
  private readonly admin = inject(AdminService);
  private readonly toast = inject(ToastService);
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly loading = signal(true);
  protected readonly kpis = signal<AdminKpiResponse | null>(null);
  protected readonly revenue = signal<RevenueReportRow[]>([]);
  protected readonly users = signal<UserReportRow[]>([]);
  protected readonly routines = signal<RoutineUsageRow[]>([]);

  ngOnInit(): void { this.load(); }

  protected load(): void {
    this.loading.set(true);
    forkJoin({
      kpis: this.admin.kpis(),
      revenue: this.reports.revenue(this.from() || undefined, this.to() || undefined),
      users: this.reports.users(this.from() || undefined, this.to() || undefined),
      routines: this.reports.routines(),
    }).pipe(finalize(() => this.loading.set(false))).subscribe({
      next: ({ kpis, revenue, users, routines }) => { this.kpis.set(kpis); this.revenue.set(revenue); this.users.set(users); this.routines.set(routines); },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected download(type: 'revenue'|'users'|'routines', format: 'csv'|'pdf'|'xlsx'): void {
    this.reports.export(type, format, this.from() || undefined, this.to() || undefined).subscribe({
      next: ({ blob, filename }) => {
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url; a.download = filename || `${type}.${format}`; a.click();
        URL.revokeObjectURL(url);
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }
}
