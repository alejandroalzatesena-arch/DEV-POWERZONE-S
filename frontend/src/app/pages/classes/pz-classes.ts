import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable, finalize, forkJoin, map, of } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import { AuthService } from '../../core/auth/auth.service';
import { User } from '../../core/auth/auth.models';
import {
  ClassBooking,
  ClassNotification,
  ClassSession,
  ClassWaitlist,
  GroupClass,
  sessionStatusLabel,
  sessionStatusTone,
} from '../../core/classes/classes.models';
import { ClassesService } from '../../core/classes/classes.service';
import { ToastService } from '../../core/ui/toast.service';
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
  protected readonly busySessionId = signal<number | null>(null);
  protected readonly classes = signal<GroupClass[]>([]);
  protected readonly sessions = signal<ClassSession[]>([]);
  protected readonly bookings = signal<ClassBooking[]>([]);
  protected readonly waitlist = signal<ClassWaitlist[]>([]);
  protected readonly notifications = signal<ClassNotification[]>([]);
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
  protected readonly activeBookings = computed(() => this.bookings().filter((b) => b.status === 'BOOKED'));
  protected readonly activeWaitlist = computed(() => this.waitlist().filter((w) => w.status === 'WAITING'));
  protected readonly unreadNotifications = computed(() => this.notifications().filter((n) => n.readAt === null));
  protected readonly waitlistedSessionIds = computed(() => new Set(this.activeWaitlist().map((w) => w.sessionId)));

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.fetchAll()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({ error: (e: unknown) => this.toast.error(ApiError.from(e).message) });
  }

  private refreshData(): void {
    this.fetchAll().subscribe({ error: (e: unknown) => this.toast.error(ApiError.from(e).message) });
  }

  private fetchAll(): Observable<void> {
    const from = new Date();
    from.setHours(0, 0, 0, 0);
    const to = new Date(from);
    to.setDate(to.getDate() + 14);
    return forkJoin({
      classes: this.classesApi.listClasses(),
      sessions: this.classesApi.listSessions({ from: from.toISOString(), to: to.toISOString() }),
      bookings: this.classesApi.myBookings(),
      waitlist: this.classesApi.myWaitlist(),
      notifications: this.classesApi.myNotifications(),
      users: this.canManage() ? this.usersApi.list() : of([]),
    }).pipe(
      map(({ classes, sessions, bookings, waitlist, notifications, users }) => {
        this.classes.set(classes);
        this.sessions.set(sessions);
        this.bookings.set(bookings);
        this.waitlist.set(waitlist);
        this.notifications.set(notifications);
        this.trainers.set(users.filter((u) => u.active && ['TRAINER', 'ADMIN', 'SUPER_ADMIN'].includes(u.role)));
        if (this.canManage() && !this.selectedClassId() && classes.length > 0) {
          this.selectClass(classes[0].id);
        }
      }),
    );
  }

  protected showAllClasses(): void {
    this.selectedClassId.set(null);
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
        this.sessions.update((list) => list.map((s) => (s.id === updated.id ? { ...s, status: updated.status } : s)));
        this.toast.success('Estado actualizado.');
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected isBookable(session: ClassSession): boolean {
    return (
      session.status === 'SCHEDULED' &&
      !session.bookedByMe &&
      session.availableSpots > 0 &&
      new Date(session.startsAt).getTime() > Date.now()
    );
  }

  protected canCancel(session: ClassSession): boolean {
    return session.bookedByMe && (this.canManage() || new Date(session.startsAt).getTime() > Date.now());
  }

  protected book(session: ClassSession): void {
    if (this.busySessionId() !== null) return;
    this.busySessionId.set(session.id);
    this.classesApi
      .book(session.id)
      .pipe(finalize(() => this.busySessionId.set(null)))
      .subscribe({
        next: (booking) => {
          this.sessions.update((list) =>
            list.map((s) =>
              s.id === session.id
                ? {
                    ...s,
                    bookedByMe: true,
                    myBookingId: booking.id,
                    bookedCount: s.bookedCount + 1,
                    availableSpots: Math.max(0, s.availableSpots - 1),
                  }
                : s,
            ),
          );
          this.bookings.update((list) => [booking, ...list]);
          this.toast.success('Reserva confirmada.');
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  protected cancel(session: ClassSession): void {
    if (this.busySessionId() !== null) return;
    this.busySessionId.set(session.id);
    this.classesApi
      .cancelBooking(session.id)
      .pipe(finalize(() => this.busySessionId.set(null)))
      .subscribe({
        next: (booking) => {
          this.sessions.update((list) =>
            list.map((s) =>
              s.id === session.id
                ? {
                    ...s,
                    bookedByMe: false,
                    myBookingId: null,
                    bookedCount: Math.max(0, s.bookedCount - 1),
                    availableSpots: s.availableSpots + 1,
                  }
                : s,
            ),
          );
          this.bookings.update((list) => list.map((b) => (b.id === booking.id ? booking : b)));
          this.toast.success('Reserva cancelada.');
          this.refreshData();
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  protected isWaitlisted(session: ClassSession): boolean {
    return this.waitlistedSessionIds().has(session.id);
  }

  protected waitlistEntry(session: ClassSession): ClassWaitlist | null {
    return this.activeWaitlist().find((w) => w.sessionId === session.id) ?? null;
  }

  protected canJoinWaitlist(session: ClassSession): boolean {
    return (
      session.status === 'SCHEDULED' &&
      !session.bookedByMe &&
      !this.isWaitlisted(session) &&
      session.availableSpots === 0 &&
      new Date(session.startsAt).getTime() > Date.now()
    );
  }

  protected joinWaitlist(session: ClassSession): void {
    if (this.busySessionId() !== null) return;
    this.busySessionId.set(session.id);
    this.classesApi
      .joinWaitlist(session.id)
      .pipe(finalize(() => this.busySessionId.set(null)))
      .subscribe({
        next: (entry) => {
          this.waitlist.update((list) => [entry, ...list.filter((w) => w.id !== entry.id)]);
          this.toast.success(`Entraste a la lista de espera (puesto #${entry.position}).`);
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  protected leaveWaitlist(sessionId: number): void {
    if (this.busySessionId() !== null) return;
    this.busySessionId.set(sessionId);
    this.classesApi
      .leaveWaitlist(sessionId)
      .pipe(finalize(() => this.busySessionId.set(null)))
      .subscribe({
        next: (entry) => {
          this.waitlist.update((list) => list.map((w) => (w.id === entry.id ? entry : w)));
          this.toast.success('Saliste de la lista de espera.');
        },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  protected markNotificationRead(notification: ClassNotification): void {
    if (notification.readAt) return;
    this.classesApi.markNotificationRead(notification.id).subscribe({
      next: (updated) => {
        this.notifications.update((list) => list.map((n) => (n.id === updated.id ? updated : n)));
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected trainerName(id: number | null): string {
    if (!id) return 'Sin asignar';
    const t = this.trainers().find((u) => u.id === id);
    return t ? `${t.firstName} ${t.lastName}` : `#${id}`;
  }

  protected formatRange(item: { startsAt: string; endsAt: string }): string {
    return this.formatDateTimeRange(item.startsAt, item.endsAt);
  }

  protected formatBookingRange(booking: ClassBooking): string {
    return this.formatDateTimeRange(booking.startsAt, booking.endsAt);
  }

  private formatDateTimeRange(startsAt: string, endsAt: string): string {
    const start = new Date(startsAt);
    const end = new Date(endsAt);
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
