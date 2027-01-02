import { Routes } from '@angular/router';
import { authGuard, guestGuard, roleGuard } from './core/auth/auth.guard';

/**
 * Rutas de la aplicacion. Las vistas de cada dominio se cargan de forma
 * diferida; los layouts agrupan las pantallas publicas y las privadas.
 */
export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    redirectTo: 'app/dashboard',
  },
  {
    path: 'auth',
    loadComponent: () =>
      import('./layouts/auth-layout/pz-auth-layout').then((m) => m.PzAuthLayout),
    children: [
      {
        path: 'login',
        title: 'Iniciar sesion | PowerZone',
        canActivate: [guestGuard],
        loadComponent: () => import('./pages/auth/login/pz-login').then((m) => m.PzLogin),
      },
      {
        path: 'register',
        title: 'Crear cuenta | PowerZone',
        canActivate: [guestGuard],
        loadComponent: () =>
          import('./pages/auth/register/pz-register').then((m) => m.PzRegister),
      },
      {
        path: 'forgot-password',
        title: 'Recuperar contrasena | PowerZone',
        loadComponent: () =>
          import('./pages/auth/forgot-password/pz-forgot-password').then(
            (m) => m.PzForgotPassword,
          ),
      },
      {
        path: 'reset-password',
        title: 'Nueva contrasena | PowerZone',
        loadComponent: () =>
          import('./pages/auth/reset-password/pz-reset-password').then(
            (m) => m.PzResetPassword,
          ),
      },
      { path: '', pathMatch: 'full', redirectTo: 'login' },
    ],
  },
  {
    path: 'app',
    canActivate: [authGuard],
    loadComponent: () => import('./layouts/shell/pz-shell').then((m) => m.PzShell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      {
        path: 'dashboard',
        title: 'Panel | PowerZone',
        loadComponent: () =>
          import('./pages/dashboard/pz-dashboard').then((m) => m.PzDashboard),
      },
      {
        path: 'routines',
        title: 'Rutinas | PowerZone',
        loadComponent: () =>
          import('./pages/routines/pz-routines').then((m) => m.PzRoutines),
      },
      {
        path: 'routines/:routineId',
        title: 'Detalle de rutina | PowerZone',
        loadComponent: () =>
          import('./pages/routines/pz-routine-detail').then((m) => m.PzRoutineDetail),
      },
      {
        path: 'progress',
        title: 'Progreso | PowerZone',
        loadComponent: () =>
          import('./pages/progress/pz-progress').then((m) => m.PzProgress),
      },
      {
        path: 'access',
        title: 'Mi QR de acceso | PowerZone',
        loadComponent: () =>
          import('./pages/access-qr/pz-access-qr').then((m) => m.PzAccessQr),
      },
      {
        path: 'reception',
        title: 'Recepcion | PowerZone',
        canActivate: [roleGuard(['TRAINER', 'ADMIN', 'SUPER_ADMIN'])],
        loadComponent: () =>
          import('./pages/reception/pz-reception').then((m) => m.PzReception),
      },
      {
        path: 'attendance',
        title: 'Asistencia y aforo | PowerZone',
        canActivate: [roleGuard(['TRAINER', 'ADMIN', 'SUPER_ADMIN'])],
        loadComponent: () =>
          import('./pages/attendance/pz-attendance').then((m) => m.PzAttendance),
      },
      {
        path: 'access-devices',
        title: 'Dispositivos de acceso | PowerZone',
        canActivate: [roleGuard(['SUPER_ADMIN'])],
        loadComponent: () =>
          import('./pages/access-devices/pz-access-devices').then((m) => m.PzAccessDevices),
      },
      {
        path: 'library',
        title: 'Biblioteca de ejercicios | PowerZone',
        loadComponent: () =>
          import('./pages/library/pz-library').then((m) => m.PzLibrary),
      },
      {
        path: 'goals',
        title: 'Metas y logros | PowerZone',
        loadComponent: () => import('./pages/goals/pz-goals').then((m) => m.PzGoals),
      },
      {
        path: 'nutrition',
        title: 'Nutricion | PowerZone',
        loadComponent: () =>
          import('./pages/nutrition/pz-nutrition').then((m) => m.PzNutrition),
      },
      {
        path: 'assignments',
        title: 'Asignacion de rutinas | PowerZone',
        canActivate: [roleGuard(['TRAINER', 'ADMIN', 'SUPER_ADMIN'])],
        loadComponent: () =>
          import('./pages/assignments/pz-assignments').then((m) => m.PzAssignments),
      },
      {
        path: 'plans',
        title: 'Planes y membresia | PowerZone',
        loadComponent: () => import('./pages/plans/pz-plans').then((m) => m.PzPlans),
      },
      {
        path: 'checkout/:paymentId',
        title: 'Confirmacion de pago | PowerZone',
        loadComponent: () =>
          import('./pages/checkout/pz-checkout').then((m) => m.PzCheckout),
      },
      {
        path: 'payments',
        title: 'Pagos y membresia | PowerZone',
        loadComponent: () =>
          import('./pages/payments/pz-payments').then((m) => m.PzPayments),
      },
      {
        path: 'members',
        title: 'Miembros | PowerZone',
        canActivate: [roleGuard(['TRAINER', 'ADMIN', 'SUPER_ADMIN'])],
        loadComponent: () => import('./pages/members/pz-members').then((m) => m.PzMembers),
      },
      {
        path: 'reports',
        title: 'Reportes | PowerZone',
        canActivate: [roleGuard(['ADMIN', 'SUPER_ADMIN'])],
        loadComponent: () => import('./pages/reports/pz-reports').then((m) => m.PzReports),
      },
      {
        path: 'classes',
        title: 'Clases | PowerZone',
        loadComponent: () => import('./pages/classes/pz-classes').then((m) => m.PzClasses),
      },
      {
        path: 'inventory',
        title: 'Inventario y guías | PowerZone',
        canActivate: [roleGuard(['TRAINER', 'ADMIN', 'SUPER_ADMIN'])],
        loadComponent: () => import('./pages/inventory/pz-inventory').then((m) => m.PzInventory),
      },
      {
        path: 'notifications',
        title: 'Notificaciones | PowerZone',
        loadComponent: () =>
          import('./pages/notifications/pz-notifications').then((m) => m.PzNotifications),
      },
      {
        path: 'messages',
        title: 'Mensajeria | PowerZone',
        loadComponent: () => import('./pages/messages/pz-messages').then((m) => m.PzMessages),
      },
      {
        path: 'gyms',
        title: 'Gimnasios | PowerZone',
        canActivate: [roleGuard(['SUPER_ADMIN'])],
        loadComponent: () => import('./pages/gyms/pz-gyms').then((m) => m.PzGyms),
      },
      {
        path: 'settings',
        title: 'Ajustes | PowerZone',
        loadComponent: () =>
          import('./pages/settings/pz-settings').then((m) => m.PzSettings),
      },
    ],
  },
  {
    path: '**',
    title: 'Pagina no encontrada | PowerZone',
    loadComponent: () => import('./pages/not-found/pz-not-found').then((m) => m.PzNotFound),
  },
];
