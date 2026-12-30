import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize, forkJoin } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import { AuthService } from '../../core/auth/auth.service';
import { ClassSession, GroupClass, sessionStatusLabel, sessionStatusTone } from '../../core/classes/classes.models';
import { ClassesService } from '../../core/classes/classes.service';
import { ToastService } from '../../core/ui/toast.service';
import { User } from '../../core/auth/auth.models';
import { UsersService } from '../../core/users/users.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-classes',
  imports: [CommonModule, ReactiveFormsModule, PzCard, PzButton, PzBadge, PzEmptyState],
  templateUrl: './pz-classes.html',
  styleUrl: './pz-classes.scss',
})
export class PzClasses implements OnInit {
  private readonly classesApi = inject(ClassesService);
  private readonly usersApi = inject(UsersService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  private readonly fb = inject(FormBuilder);

  protected readonly loading = signal(true);
  protected readonly savingClass = signal(false);
  protected readonly savingSession = signal(false);
  protected readonly classes = signal<GroupClass[]>([]);
  protected readonly sessions = signal<ClassSession[]>([]);
  protected readonly trainers = signal<User[]>([]);
  protected readonly selectedClassId = signal<number | null>(null);
  protected readonly canManage = this.auth.isStaff;
  protected readonly statusLabel = sessionStatusLabel;
  protected readonly statusTone = sessionStatusTone;

  protected readonly classForm = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(120)]],
    description: [''],
    trainerId: [''],
    location: [''],
    capacity: [12, [Validators.required, Validators.min(1)]],
    status: ['ACTIVE' as 'ACTIVE' | 'INACTIVE'],
  });

  protected readonly sessionForm = this.fb.nonNullable.group({
    classId: ['', [Validators.required]],
    trainerId: [''],
    startsAt: ['', [Validators.required]],
    endsAt: ['', [Validators.required]],
    capacity: [12, [Validators.required, Validators.min(1)]],
    notes: [''],
  });

  protected readonly selectedClass = computed(() => this.classes().find((c) => c.id === this.selectedClassId()) ?? null);
  protected readonly visibleSessions = computed(() => {
    const id = this.selectedClassId();
    const list = this.sessions();
    return id ? list.filter((s) => s.classId === id) : list;
  });

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    const from = new Date();
    from.setHours(0, 0, 0, 0);
    const to = new Date(from);
    to.setDate(to.getDate() + 14);
    forkJoin({
      classes: this.classesApi.listClasses(),
      sessions: this.classesApi.listSessions({ from: from.toISOString(), to: to.toISOString() }),
      users: this.usersApi.list(),
    })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: ({ classes, sessions, users }) => {
          this.classes.set(classes);
          this.sessions.set(sessions);
          this.trainers.set(users.filter((u) => u.active && ['TRAINER', 'ADMIN', 'SUPER_ADMIN'].includes(u.role)));
          if (!this.selectedClassId() && classes.length > 0) {
            this.selectClass(classes[0].id);
          }
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  protected selectClass(id: number): void {
    this.selectedClassId.set(id);
    const c = this.classes().find((x) => x.id === id);
    if (c) {
      this.classForm.patchValue({
        name: c.name,
        description: c.description ?? '',
        trainerId: c.trainerId ? String(c.trainerId) : '',
        location: c.location ?? '',
        capacity: c.capacity,
        status: c.status,
      });
      this.sessionForm.patchValue({ classId: String(c.id), capacity: c.capacity, trainerId: c.trainerId ? String(c.trainerId) : '' });
    }
  }

  protected newClass(): void {
    this.selectedClassId.set(null);
    this.classForm.reset({ name: '', description: '', trainerId: '', location: '', capacity: 12, status: 'ACTIVE' });
    this.sessionForm.patchValue({ classId: '' });
  }

  protected saveClass(): void {
    if (this.classForm.invalid || this.savingClass()) {
      this.classForm.markAllAsTouched();
      return;
    }
    const v = this.classForm.getRawValue();
    const payload = {
      name: v.name.trim(),
      description: v.description.trim() || null,
      trainerId: v.trainerId ? Number(v.trainerId) : null,
      location: v.location.trim() || null,
      capacity: Number(v.capacity),
      status: v.status,
    };
    this.savingClass.set(true);
    const selected = this.selectedClassId();
    const req = selected ? this.classesApi.updateClass(selected, payload) : this.classesApi.createClass(payload);
    req.pipe(finalize(() => this.savingClass.set(false))).subscribe({
      next: (saved) => {
        this.toast.success(selected ? 'Clase actualizada.' : 'Clase creada.');
        this.upsertClass(saved);
        this.selectClass(saved.id);
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected saveSession(): void {
    if (this.sessionForm.invalid || this.savingSession()) {
      this.sessionForm.markAllAsTouched();
      return;
    }
    const v = this.sessionForm.getRawValue();
    const classId = Number(v.classId);
    const startsAt = new Date(v.startsAt);
    const endsAt = new Date(v.endsAt);
    if (Number.isNaN(startsAt.getTime()) || Number.isNaN(endsAt.getTime())) {
      this.toast.error('Fecha/hora invalida.');
      return;
    }
    const payload = {
      trainerId: v.trainerId ? Number(v.trainerId) : null,
      startsAt: startsAt.toISOString(),
      endsAt: endsAt.toISOString(),
      capacity: Number(v.capacity),
      notes: v.notes.trim() || null,
      status: 'SCHEDULED' as const,
    };
    this.savingSession.set(true);
    this.classesApi
      .createSession(classId, payload)
      .pipe(finalize(() => this.savingSession.set(false)))
      .subscribe({
        next: (session) => {
          this.sessions.update((list) => [...list, session].sort((a, b) => a.startsAt.localeCompare(b.startsAt)));
          this.toast.success('Sesion programada.');
          this.sessionForm.patchValue({ startsAt: '', endsAt: '', notes: '' });
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  protected setSessionStatus(session: ClassSession, status: 'SCHEDULED' | 'CANCELLED' | 'COMPLETED'): void {
    this.classesApi.updateSessionStatus(session.id, status).subscribe({
      next: (updated) => {
        this.sessions.update((list) => list.map((s) => (s.id === updated.id ? updated : s)));
        this.toast.success('Estado actualizado.');
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected trainerName(id: number | null): string {
    if (!id) return 'Sin asignar';
    const t = this.trainers().find((u) => u.id === id);
    return t ? `${t.firstName} ${t.lastName}` : `#${id}`;
  }

  protected formatRange(session: ClassSession): string {
    const start = new Date(session.startsAt);
    const end = new Date(session.endsAt);
    const day = start.toLocaleDateString('es-CO', { weekday: 'short', day: '2-digit', month: 'short' });
    const sh = start.toLocaleTimeString('es-CO', { hour: '2-digit', minute: '2-digit' });
    const eh = end.toLocaleTimeString('es-CO', { hour: '2-digit', minute: '2-digit' });
    return `${day} · ${sh} - ${eh}`;
  }

  private upsertClass(saved: GroupClass): void {
    this.classes.update((list) => {
      const idx = list.findIndex((c) => c.id === saved.id);
      if (idx === -1) return [saved, ...list];
      const copy = [...list];
      copy[idx] = saved;
      return copy;
    });
  }
}
