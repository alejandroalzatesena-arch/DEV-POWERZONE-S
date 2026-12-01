import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import {
  ChartPoint,
  ProgressEntry,
  ProgressSummary,
} from '../../core/progress/progress.models';
import { ProgressService } from '../../core/progress/progress.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-progress',
  imports: [ReactiveFormsModule, RouterLink, DecimalPipe, PzCard, PzBadge, PzEmptyState],
  templateUrl: './pz-progress.html',
  styleUrl: './pz-progress.scss',
})
export class PzProgress implements OnInit {
  private readonly progress = inject(ProgressService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly summary = signal<ProgressSummary[]>([]);
  protected readonly entries = signal<ProgressEntry[]>([]);
  protected readonly charts = signal<ChartPoint[]>([]);
  protected readonly loadingSummary = signal(false);
  protected readonly loadingEntries = signal(false);
  protected readonly loadingCharts = signal(false);
  protected readonly errorMessage = signal('');

  protected readonly filterForm = this.fb.group({
    exerciseId: [''],
  });

  protected readonly totalSessions = computed(() =>
    this.summary().reduce((total, item) => total + item.sessions, 0),
  );

  protected readonly bestWeight = computed(() => {
    const weights = this.summary()
      .map((item) => item.maxWeightKg)
      .filter((value): value is number => typeof value === 'number');
    return weights.length === 0 ? null : Math.max(...weights);
  });

  protected readonly chartPoints = computed(() => {
    const points = this.charts();
    if (points.length === 0) {
      return [];
    }
    const values = points.map((point) =>
      Number(point.volumeKg ?? point.maxWeightKg ?? point.sessions),
    );
    const max = Math.max(...values, 1);
    const min = Math.min(...values, 0);
    const span = max - min || 1;
    const width = 600;
    const height = 220;
    const padX = 28;
    const padY = 24;

    return points.map((point, index) => {
      const value = values[index];
      const x =
        points.length === 1
          ? width / 2
          : padX + (index * (width - padX * 2)) / (points.length - 1);
      const y = height - padY - ((value - min) / span) * (height - padY * 2);
      return { ...point, x, y, value };
    });
  });

  protected readonly chartPath = computed(() =>
    this.chartPoints()
      .map((point, index) => `${index === 0 ? 'M' : 'L'}${point.x.toFixed(1)} ${point.y.toFixed(1)}`)
      .join(' '),
  );

  protected readonly chartPeak = computed(() => {
    const points = this.chartPoints();
    return points.length === 0 ? 0 : Math.max(...points.map((point) => point.value));
  });

  ngOnInit(): void {
    this.loadSummary();
    this.loadEntries();
  }

  protected applyFilter(): void {
    this.loadEntries();
  }

  protected clearFilter(): void {
    this.filterForm.reset({ exerciseId: '' });
    this.loadEntries();
  }

  private loadSummary(): void {
    this.loadingSummary.set(true);
    this.progress
      .summary()
      .pipe(finalize(() => this.loadingSummary.set(false)))
      .subscribe({
        next: (summary) => this.summary.set(summary),
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
  }

  private loadEntries(): void {
    const raw = this.filterForm.getRawValue().exerciseId;
    const exerciseId = raw ? Number(raw) : undefined;

    this.loadingEntries.set(true);
    this.progress
      .list({ exerciseId })
      .pipe(finalize(() => this.loadingEntries.set(false)))
      .subscribe({
        next: (entries) => this.entries.set(entries),
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
    this.loadCharts(exerciseId);
  }

  private loadCharts(exerciseId?: number): void {
    this.loadingCharts.set(true);
    this.progress
      .charts({ exerciseId })
      .pipe(finalize(() => this.loadingCharts.set(false)))
      .subscribe({
        next: (charts) => this.charts.set(charts),
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
  }
}
