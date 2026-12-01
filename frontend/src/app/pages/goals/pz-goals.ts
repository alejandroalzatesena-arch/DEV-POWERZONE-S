import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize, forkJoin } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import {
  Achievement,
  CreateGoalPayload,
  Goal,
  GoalMetric,
  GoalStatus,
  METRIC_OPTIONS,
  STATUS_LABELS,
} from '../../core/goals/goal.models';
import { GoalService } from '../../core/goals/goal.service';
import { LibraryExercise } from '../../core/library/library.models';
import { LibraryService } from '../../core/library/library.service';
import { ToastService } from '../../core/ui/toast.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-goals',
  imports: [ReactiveFormsModule, PzCard, PzButton, PzBadge, PzEmptyState],
  templateUrl: './pz-goals.html',
  styleUrl: './pz-goals.scss',
})
export class PzGoals implements OnInit {
  private readonly goals = inject(GoalService);
  private readonly library = inject(LibraryService);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly toast = inject(ToastService);

  protected readonly metricOptions = METRIC_OPTIONS;
  protected readonly statusLabels = STATUS_LABELS;

  protected readonly goalsList = signal<Goal[]>([]);
  protected readonly achievements = signal<Achievement[]>([]);
  protected readonly exercises = signal<LibraryExercise[]>([]);
  protected readonly loading = signal(false);
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal('');

  protected readonly completedCount = computed(
    () => this.goalsList().filter((goal) => goal.achieved).length,
  );
  protected readonly earnedCount = computed(
    () => this.achievements().filter((item) => item.earned).length,
  );

  protected readonly form = this.fb.group({
    title: ['', [Validators.required, Validators.maxLength(120)]],
    metric: ['SESSIONS' as GoalMetric, [Validators.required]],
    exerciseId: [''],
    targetValue: [10, [Validators.required, Validators.min(0.01)]],
    unit: ['sesiones', [Validators.required, Validators.maxLength(20)]],
    dueDate: [''],
  });

  ngOnInit(): void {
    this.load();
  }

  protected isWeightGoal(): boolean {
    return this.form.controls.metric.value === 'EXERCISE_WEIGHT';
  }

  protected onMetricChange(): void {
    const metric = this.form.controls.metric.value;
    const option = this.metricOptions.find((item) => item.value === metric);
    this.form.controls.unit.setValue(option?.unit ?? 'sesiones');
    if (metric !== 'EXERCISE_WEIGHT') {
      this.form.controls.exerciseId.setValue('');
    }
  }

  protected create(): void {
    this.errorMessage.set('');
    if (this.form.invalid || this.submitting()) {
      this.form.markAllAsTouched();
      return;
    }

    const value = this.form.getRawValue();
    const payload: CreateGoalPayload = {
      title: value.title.trim(),
      metric: value.metric,
      targetValue: Number(value.targetValue),
      unit: value.unit.trim(),
      exerciseId:
        value.metric === 'EXERCISE_WEIGHT' && value.exerciseId
          ? Number(value.exerciseId)
          : null,
      dueDate: value.dueDate || null,
    };

    this.submitting.set(true);
    this.goals
      .create(payload)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => {
          this.toast.success('Meta creada. Tu avance se calcula automáticamente.');
          this.form.patchValue({ title: '', targetValue: 10 });
          this.load();
        },
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
  }

  protected updateStatus(goal: Goal, status: GoalStatus): void {
    this.goals.updateStatus(goal.id, status).subscribe({
      next: () => {
        this.toast.success(`Meta marcada como ${this.statusLabels[status].toLowerCase()}.`);
        this.load();
      },
      error: (error: unknown) => this.toast.error(ApiError.from(error).message),
    });
  }

  protected remove(goal: Goal): void {
    this.goals.remove(goal.id).subscribe({
      next: () => {
        this.toast.success('Meta eliminada.');
        this.load();
      },
      error: (error: unknown) => this.toast.error(ApiError.from(error).message),
    });
  }

  protected metricLabel(metric: GoalMetric): string {
    return this.metricOptions.find((item) => item.value === metric)?.label ?? metric;
  }

  protected statusTone(goal: Goal): 'success' | 'warning' | 'neutral' {
    if (goal.achieved) return 'success';
    return goal.status === 'CANCELLED' ? 'warning' : 'neutral';
  }

  private load(): void {
    this.loading.set(true);
    forkJoin({
      goals: this.goals.list(),
      achievements: this.goals.achievements(),
      exercises: this.library.search(),
    })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: ({ goals, achievements, exercises }) => {
          this.goalsList.set(goals);
          this.achievements.set(achievements);
          this.exercises.set(exercises);
        },
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
  }
}
