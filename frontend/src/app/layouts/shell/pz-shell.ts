import { Component, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { ROLE_LABELS } from '../../core/auth/auth.models';
import { PzIcon, PzIconName } from '../../shared/ui/icon/pz-icon';

interface NavItem {
  label: string;
  path: string;
  exact: boolean;
  hint: string;
  icon: PzIconName;
}

@Component({
  selector: 'pz-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, PzIcon],
  templateUrl: './pz-shell.html',
  styleUrl: './pz-shell.scss',
})
export class PzShell {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly user = this.auth.user;
  protected readonly displayName = this.auth.displayName;
  protected readonly initials = computed(() => {
    const user = this.user();
    if (!user) {
      return 'PZ';
    }
    return `${user.firstName.charAt(0)}${user.lastName.charAt(0)}`.toUpperCase();
  });
  protected readonly roleLabel = computed(() => {
    const role = this.user()?.role;
    return role ? ROLE_LABELS[role] : 'Miembro';
  });

  private readonly memberNavItems: NavItem[] = [
    { label: 'Panel', path: '/app/dashboard', exact: true, hint: 'Resumen general', icon: 'dashboard' },
    {
      label: 'Mi QR',
      path: '/app/access',
      exact: false,
      hint: 'Entrada y salida por QR',
      icon: 'access',
    },
    {
      label: 'Rutinas',
      path: '/app/routines',
      exact: false,
      hint: 'Generacion y seguimiento',
      icon: 'routines',
    },
    {
      label: 'Progreso',
      path: '/app/progress',
      exact: false,
      hint: 'Cargas y evolucion',
      icon: 'progress',
    },
    {
      label: 'Biblioteca',
      path: '/app/library',
      exact: false,
      hint: 'Ejercicios y guias',
      icon: 'library',
    },
    {
      label: 'Metas',
      path: '/app/goals',
      exact: false,
      hint: 'Objetivos y logros',
      icon: 'goals',
    },
    {
      label: 'Nutricion',
      path: '/app/nutrition',
      exact: false,
      hint: 'Comidas y macros',
      icon: 'nutrition',
    },
    {
      label: 'Clases',
      path: '/app/classes',
      exact: false,
      hint: 'Horarios y reservas',
      icon: 'classes',
    },
    {
      label: 'Pagos',
      path: '/app/payments',
      exact: false,
      hint: 'Membresia y comprobantes',
      icon: 'payments',
    },
    {
      label: 'Ajustes',
      path: '/app/settings',
      exact: false,
      hint: 'Cuenta y perfil',
      icon: 'settings',
    },
  ];

  private readonly staffNavItems: NavItem[] = [
    ...this.memberNavItems.slice(0, 7),
    {
      label: 'Recepcion',
      path: '/app/reception',
      exact: false,
      hint: 'Escaneo QR de acceso',
      icon: 'access',
    },
    {
      label: 'Asistencia',
      path: '/app/attendance',
      exact: false,
      hint: 'Entradas, salidas y aforo',
      icon: 'attendance',
    },
    {
      label: 'Miembros',
      path: '/app/members',
      exact: false,
      hint: 'Directorio del gimnasio',
      icon: 'members',
    },
    {
      label: 'Asignaciones',
      path: '/app/assignments',
      exact: false,
      hint: 'Rutinas por miembro',
      icon: 'assignments',
    },
    {
      label: 'Clases',
      path: '/app/classes',
      exact: false,
      hint: 'Clases grupales y horarios',
      icon: 'classes',
    },
    {
      label: 'Reportes',
      path: '/app/reports',
      exact: false,
      hint: 'Ingresos y uso',
      icon: 'progress',
    },
    ...this.memberNavItems.slice(8),
  ];

  private readonly superAdminNavItems: NavItem[] = [
    ...this.staffNavItems.slice(0, 12),
    {
      label: 'Dispositivos',
      path: '/app/access-devices',
      exact: false,
      hint: 'Tablets y celulares de recepcion',
      icon: 'settings',
    },
    {
      label: 'Gimnasios',
      path: '/app/gyms',
      exact: false,
      hint: 'Administracion multi-gimnasio',
      icon: 'settings',
    },
    ...this.staffNavItems.slice(12),
  ];

  protected readonly visibleNavItems = computed(() => {
    const role = this.user()?.role;
    if (role === 'SUPER_ADMIN') return this.superAdminNavItems;
    return this.auth.isStaff() ? this.staffNavItems : this.memberNavItems;
  });

  protected logout(): void {
    this.auth.logout();
    void this.router.navigate(['/auth/login']);
  }
}
