import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import {
  ExperienceLevel,
  GOAL_OPTIONS,
  Goal,
  LEVEL_OPTIONS,
  Role,
  UpdateProfilePayload,
} from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { GymsService } from '../../core/gyms/gyms.service';
import { BillingService } from '../../core/billing/billing.service';
import { BillingPlan } from '../../core/billing/billing.models';
import { Gym } from '../../core/gyms/gym.models';
import { ToastService } from '../../core/ui/toast.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';

const ROLE_LABELS: Record<Role, string> = {
  MEMBER: 'Miembro',
  TRAINER: 'Entrenador',
  ADMIN: 'Administrador',
  SUPER_ADMIN: 'Super administrador',
};

@Component({
  selector: 'pz-settings',
  imports: [ReactiveFormsModule, PzBadge, PzButton, PzCard, DecimalPipe],
  templateUrl: './pz-settings.html',
  styleUrl: './pz-settings.scss',
})
export class PzSettings implements OnInit {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly auth = inject(AuthService);
  private readonly gyms = inject(GymsService);
  private readonly toast = inject(ToastService);
  private readonly billing = inject(BillingService);

  protected readonly goalOptions = GOAL_OPTIONS;
  protected readonly levelOptions = LEVEL_OPTIONS;

  protected readonly user = this.auth.user;
  protected readonly roleLabel = computed(() => ROLE_LABELS[this.user()?.role ?? 'MEMBER']);
  protected readonly saving = signal(false);
  protected readonly sendingReset = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly submitted = signal(false);
  protected readonly gym = signal<Gym | null>(null);
  protected readonly gymSaving = signal(false);
  protected readonly plans = signal<BillingPlan[]>([]);
  protected readonly planSaving = signal(false);
  protected readonly editingPlanId = signal<number | null>(null);
  protected readonly gymForm = this.fb.group({
    name: ['', [Validators.required]], legalName: [''], email: [''], phone: [''], address: [''], city: [''],
    country: ['CO'], timezone: ['America/Bogota', [Validators.required]], logoUrl: [''], primaryColor: ['#E53935'],
    accentColor: ['#111827'], openingTime: ['05:00'], closingTime: ['22:00'], maxCapacity: [200, [Validators.required, Validators.min(1)]],
  });

  protected readonly planForm = this.fb.group({
    code: ['', [Validators.required]], name: ['', [Validators.required]], description: [''],
    priceCents: [0, [Validators.required, Validators.min(0)]], currency: ['COP', [Validators.required]],
    durationDays: [30, [Validators.required, Validators.min(1)]], sortOrder: [0], active: [true],
  });

  protected readonly form = this.fb.group({
    firstName: ['', [Validators.required, Validators.maxLength(80)]],
    lastName: ['', [Validators.required, Validators.maxLength(80)]],
    phone: ['', [Validators.maxLength(30)]],
    birthDate: [''],
    heightCm: ['', [Validators.min(50), Validators.max(250)]],
    weightKg: ['', [Validators.min(20), Validators.max(300)]],
    goal: [''],
    experienceLevel: [''],
    daysPerWeek: ['', [Validators.min(2), Validators.max(7)]],
  });

  ngOnInit(): void {
    this.fillFromUser();
    if (this.auth.isAdmin()) {
      this.gyms.current().subscribe({ next: (gym) => { this.gym.set(gym); this.gymForm.patchValue({
        name: gym.name, legalName: gym.legalName ?? '', email: gym.email ?? '', phone: gym.phone ?? '', address: gym.address ?? '',
        city: gym.city ?? '', country: gym.country ?? 'CO', timezone: gym.timezone, logoUrl: gym.logoUrl ?? '',
        primaryColor: gym.primaryColor ?? '#E53935', accentColor: gym.accentColor ?? '#111827', openingTime: gym.openingTime ?? '05:00',
        closingTime: gym.closingTime ?? '22:00', maxCapacity: gym.maxCapacity ?? 200,
      }); }, error: (e: unknown) => this.toast.error(ApiError.from(e).message) });
      this.billing.adminPlans().subscribe({ next: (p) => this.plans.set(p), error: () => {} });
    }
  }

  protected invalid(control: string): boolean {
    const field = this.form.get(control);
    return !!field && field.invalid && (field.dirty || field.touched || this.submitted());
  }

  protected discard(): void {
    this.errorMessage.set('');
    this.submitted.set(false);
    this.fillFromUser();
  }

  protected save(): void {
    this.submitted.set(true);
    this.errorMessage.set('');

    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }

    const value = this.form.getRawValue();
    const payload: UpdateProfilePayload = {
      firstName: value.firstName.trim(),
      lastName: value.lastName.trim(),
      phone: value.phone.trim(),
      birthDate: value.birthDate || null,
      heightCm: toNumber(value.heightCm),
      weightKg: toNumber(value.weightKg),
      goal: (value.goal || null) as Goal | null,
      experienceLevel: (value.experienceLevel || null) as ExperienceLevel | null,
      daysPerWeek: toNumber(value.daysPerWeek),
    };

    this.saving.set(true);
    this.auth
      .updateProfile(payload)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: () => {
          this.form.markAsPristine();
          this.toast.success('Tu perfil se actualizo correctamente.');
        },
        error: (error: unknown) => {
          this.errorMessage.set(describeError(error));
        },
      });
  }

  protected sendPasswordReset(): void {
    const email = this.user()?.email;
    if (!email || this.sendingReset()) {
      return;
    }

    this.sendingReset.set(true);
    this.auth
      .forgotPassword(email)
      .pipe(finalize(() => this.sendingReset.set(false)))
      .subscribe({
        next: () => this.toast.success(`Te enviamos un enlace a ${email}.`),
        error: (error: unknown) => this.toast.error(ApiError.from(error).message),
      });
  }


  protected editPlan(plan: BillingPlan): void {
    this.editingPlanId.set(plan.id);
    this.planForm.patchValue({ code: plan.code, name: plan.name, description: plan.description ?? '', priceCents: plan.priceCents, currency: plan.currency, durationDays: plan.durationDays, sortOrder: plan.sortOrder, active: plan.active });
  }

  protected newPlan(): void {
    this.editingPlanId.set(null);
    this.planForm.reset({ code: '', name: '', description: '', priceCents: 0, currency: 'COP', durationDays: 30, sortOrder: 0, active: true });
  }

  protected savePlan(): void {
    if (this.planForm.invalid || this.planSaving()) { this.planForm.markAllAsTouched(); return; }
    this.planSaving.set(true);
    const raw = this.planForm.getRawValue();
    const payload = { ...raw, description: raw.description || null };
    const id = this.editingPlanId();
    const req = id ? this.billing.updatePlan(id, payload) : this.billing.createPlan(payload);
    req.pipe(finalize(() => this.planSaving.set(false))).subscribe({
      next: () => { this.toast.success(id ? 'Plan actualizado.' : 'Plan creado.'); this.newPlan(); this.billing.adminPlans().subscribe({ next: (p) => this.plans.set(p) }); },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }
  protected saveGym(): void {
    if (this.gymForm.invalid || this.gymSaving()) { this.gymForm.markAllAsTouched(); return; }
    this.gymSaving.set(true);
    this.gyms.updateCurrent(this.gymForm.getRawValue())
      .pipe(finalize(() => this.gymSaving.set(false)))
      .subscribe({
        next: (gym) => { this.gym.set(gym); this.toast.success('Configuracion del gimnasio actualizada.'); },
        error: (e: unknown) => this.toast.error(ApiError.from(e).message),
      });
  }

  private fillFromUser(): void {
    const user = this.user();
    if (!user) {
      return;
    }

    this.form.reset({
      firstName: user.firstName,
      lastName: user.lastName,
      phone: user.phone ?? '',
      birthDate: user.birthDate ?? '',
      heightCm: toInput(user.heightCm),
      weightKg: toInput(user.weightKg),
      goal: user.goal ?? '',
      experienceLevel: user.experienceLevel ?? '',
      daysPerWeek: toInput(user.daysPerWeek),
    });
  }
}

function toInput(value: number | null | undefined): string {
  return value === null || value === undefined ? '' : String(value);
}

function toNumber(value: string): number | null {
  if (`${value}`.trim() === '') {
    return null;
  }
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : null;
}

function describeError(error: unknown): string {
  const apiError = ApiError.from(error);
  if (apiError.code === 'VALIDATION_ERROR') {
    const first = Object.values(apiError.fieldErrors)[0];
    return first ?? 'Revisa los datos del formulario.';
  }
  return apiError.message;
}
