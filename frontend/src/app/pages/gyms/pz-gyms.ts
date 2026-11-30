import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import { Gym } from '../../core/gyms/gym.models';
import { GymsService } from '../../core/gyms/gyms.service';
import { ToastService } from '../../core/ui/toast.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';

@Component({
  selector: 'pz-gyms',
  imports: [ReactiveFormsModule, FormsModule, PzBadge, PzButton, PzCard],
  templateUrl: './pz-gyms.html',
  styleUrl: './pz-gyms.scss',
})
export class PzGyms implements OnInit {
  private readonly gymsService = inject(GymsService);
  private readonly toast = inject(ToastService);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly gyms = signal<Gym[]>([]);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly editingId = signal<number | null>(null);

  protected readonly form = this.fb.group({
    name: ['', Validators.required], slug: ['', Validators.required], legalName: [''], email: [''], phone: [''],
    address: [''], city: [''], country: ['CO'], timezone: ['America/Bogota', Validators.required], logoUrl: [''],
    primaryColor: ['#E53935'], accentColor: ['#111827'], openingTime: ['05:00'], closingTime: ['22:00'],
    maxCapacity: [200, [Validators.required, Validators.min(1)]], active: [true],
  });

  ngOnInit(): void { this.load(); }

  protected load(): void {
    this.loading.set(true);
    this.gymsService.list().pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (gyms) => this.gyms.set(gyms),
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }

  protected edit(gym: Gym): void {
    this.editingId.set(gym.id);
    this.form.patchValue({
      name: gym.name, slug: gym.slug, legalName: gym.legalName ?? '', email: gym.email ?? '', phone: gym.phone ?? '',
      address: gym.address ?? '', city: gym.city ?? '', country: gym.country ?? 'CO', timezone: gym.timezone,
      logoUrl: gym.logoUrl ?? '', primaryColor: gym.primaryColor ?? '#E53935', accentColor: gym.accentColor ?? '#111827',
      openingTime: gym.openingTime ?? '05:00', closingTime: gym.closingTime ?? '22:00', maxCapacity: gym.maxCapacity ?? 200, active: gym.active,
    });
  }

  protected reset(): void { this.editingId.set(null); this.form.reset({ country:'CO', timezone:'America/Bogota', primaryColor:'#E53935', accentColor:'#111827', openingTime:'05:00', closingTime:'22:00', maxCapacity:200, active:true }); }

  protected save(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.saving.set(true);
    const payload = this.form.getRawValue();
    const req = this.editingId() ? this.gymsService.update(this.editingId()!, payload) : this.gymsService.create(payload);
    req.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: () => { this.toast.success(this.editingId() ? 'Gimnasio actualizado.' : 'Gimnasio creado.'); this.reset(); this.load(); },
      error: (e: unknown) => this.toast.error(ApiError.from(e).message),
    });
  }
}
