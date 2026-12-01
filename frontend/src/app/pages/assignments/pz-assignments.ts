import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize, forkJoin } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import { Assignment, CreateAssignmentPayload } from '../../core/assignments/assignment.models';
import { AssignmentService } from '../../core/assignments/assignment.service';
import { User } from '../../core/auth/auth.models';
import { GOAL_LABELS, RoutineSummary } from '../../core/routines/routine.models';
import { RoutineService } from '../../core/routines/routine.service';
import { ToastService } from '../../core/ui/toast.service';
import { UsersService } from '../../core/users/users.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-assignments',
  imports: [ReactiveFormsModule, DatePipe, PzCard, PzButton, PzBadge, PzEmptyState],
  templateUrl: './pz-assignments.html',
  styleUrl: './pz-assignments.scss',
})
export class PzAssignments implements OnInit {
  private readonly assignments = inject(AssignmentService);
  private readonly routineService = inject(RoutineService);
  private readonly usersService = inject(UsersService);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly toast = inject(ToastService);

  protected readonly goalLabels = GOAL_LABELS;

  protected readonly list = signal<Assignment[]>([]);
  protected readonly routines = signal<RoutineSummary[]>([]);
  protected readonly users = signal<User[]>([]);
  protected readonly loading = signal(false);
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal('');

  protected readonly activeAssignments = computed(
    () => this.list().filter((item) => item.status === 'ACTIVE').length,
  );
  protected readonly availableRoutines = computed(() =>
    this.routines().filter((routine) => routine.status === 'ACTIVE'),
  );
  protected readonly members = computed(() =>
    this.users().filter((user) => user.active && user.role === 'MEMBER'),
  );

  protected readonly form = this.fb.group({
    routineId: ['', [Validators.required]],
    userId: ['', [Validators.required]],
    notes: [''],
  });

  ngOnInit(): void {
    this.load();
  }

  protected assign(): void {
    this.errorMessage.set('');
    if (this.form.invalid || this.submitting()) {
      this.form.markAllAsTouched();
      return;
    }

    const value = this.form.getRawValue();
    const payload: CreateAssignmentPayload = {
      routineId: Number(value.routineId),
      userId: Number(value.userId),
      notes: value.notes.trim() || null,
    };

    this.submitting.set(true);
    this.assignments
      .create(payload)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => {
          this.toast.success('Rutina asignada. El miembro ya puede verla.');
          this.form.patchValue({ notes: '' });
          this.loadAssignments();
        },
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
  }

  protected remove(assignment: Assignment): void {
    this.assignments.remove(assignment.id).subscribe({
      next: () => {
        this.toast.success('Asignación retirada.');
        this.loadAssignments();
      },
      error: (error: unknown) => this.toast.error(ApiError.from(error).message),
    });
  }

  protected statusTone(status: Assignment['status']): 'success' | 'warning' | 'neutral' {
    if (status === 'ACTIVE') return 'success';
    return status === 'REPLACED' ? 'neutral' : 'warning';
  }

  protected routineName(routineId: number): string {
    return this.routines().find((routine) => routine.id === routineId)?.name ?? `Rutina ${routineId}`;
  }

  private load(): void {
    this.loading.set(true);
    forkJoin({
      assignments: this.assignments.list(),
      routines: this.routineService.catalog(),
      users: this.usersService.list(),
    })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: ({ assignments, routines, users }) => {
          this.list.set(assignments);
          this.routines.set(routines);
          this.users.set(users);
        },
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
  }

  private loadAssignments(): void {
    this.assignments.list().subscribe({
      next: (assignments) => this.list.set(assignments),
      error: (error: unknown) => this.toast.error(ApiError.from(error).message),
    });
  }
}
