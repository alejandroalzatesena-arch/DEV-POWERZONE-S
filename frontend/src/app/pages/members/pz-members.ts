import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize, forkJoin } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import { ROLE_LABELS, User } from '../../core/auth/auth.models';
import { ToastService } from '../../core/ui/toast.service';
import { UsersService } from '../../core/users/users.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-members',
  imports: [FormsModule, PzCard, PzButton, PzBadge, PzEmptyState],
  templateUrl: './pz-members.html',
  styleUrl: './pz-members.scss',
})
export class PzMembers implements OnInit {
  private readonly usersService = inject(UsersService);
  private readonly toast = inject(ToastService);

  protected readonly users = signal<User[]>([]);
  protected readonly loading = signal(true);
  protected readonly busyId = signal<number | null>(null);
  protected readonly query = signal('');
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly roles: User['role'][] = ['MEMBER', 'TRAINER', 'ADMIN', 'SUPER_ADMIN'];

  protected readonly filtered = computed(() => {
    const q = this.query().trim().toLowerCase();
    if (!q) return this.users();
    return this.users().filter((u) =>
      [u.firstName, u.lastName, u.email, u.role].some((v) => String(v).toLowerCase().includes(q)));
  });

  ngOnInit(): void { this.load(); }

  protected load(): void {
    this.loading.set(true);
    this.usersService.list().pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (users) => this.users.set(users),
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected updateRole(user: User, role: string): void {
    if (role === user.role) return;
    this.busyId.set(user.id);
    this.usersService.changeRole(user.id, role).pipe(finalize(() => this.busyId.set(null))).subscribe({
      next: (updated) => {
        this.users.update((list) => list.map((u) => (u.id === updated.id ? updated : u)));
        this.toast.success('Rol actualizado.');
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected toggleActive(user: User): void {
    this.busyId.set(user.id);
    this.usersService.setActive(user.id, !user.active).pipe(finalize(() => this.busyId.set(null))).subscribe({
      next: (updated) => {
        this.users.update((list) => list.map((u) => (u.id === updated.id ? updated : u)));
        this.toast.success(updated.active ? 'Usuario activado.' : 'Usuario desactivado.');
      },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }
}
