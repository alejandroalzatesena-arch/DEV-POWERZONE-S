import { Component, OnInit, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize, forkJoin } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import {
  CreateMealPayload,
  DailyNutrition,
  Food,
  MEAL_LABELS,
  MEAL_OPTIONS,
  MealEntry,
  MealType,
} from '../../core/nutrition/nutrition.models';
import { NutritionService } from '../../core/nutrition/nutrition.service';
import { ToastService } from '../../core/ui/toast.service';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

@Component({
  selector: 'pz-nutrition',
  imports: [ReactiveFormsModule, PzCard, PzButton, PzBadge, PzEmptyState],
  templateUrl: './pz-nutrition.html',
  styleUrl: './pz-nutrition.scss',
})
export class PzNutrition implements OnInit {
  private readonly nutrition = inject(NutritionService);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly toast = inject(ToastService);

  protected readonly mealOptions = MEAL_OPTIONS;
  protected readonly mealLabels = MEAL_LABELS;

  protected readonly foods = signal<Food[]>([]);
  protected readonly daily = signal<DailyNutrition | null>(null);
  protected readonly loading = signal(false);
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal('');

  protected readonly today = new Date().toISOString().slice(0, 10);

  protected readonly form = this.fb.group({
    date: [this.today, [Validators.required]],
    mealType: ['BREAKFAST' as MealType, [Validators.required]],
    foodId: ['', [Validators.required]],
    quantity: [1, [Validators.required, Validators.min(0.1), Validators.max(20)]],
    notes: [''],
  });

  ngOnInit(): void {
    this.load();
  }

  protected onDateChange(): void {
    this.loadDaily();
  }

  protected addMeal(): void {
    this.errorMessage.set('');
    if (this.form.invalid || this.submitting()) {
      this.form.markAllAsTouched();
      return;
    }

    const value = this.form.getRawValue();
    const payload: CreateMealPayload = {
      entryDate: value.date,
      mealType: value.mealType,
      foodId: Number(value.foodId),
      quantity: Number(value.quantity),
      notes: value.notes.trim() || null,
    };

    this.submitting.set(true);
    this.nutrition
      .register(payload)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => {
          this.toast.success('Comida registrada.');
          this.form.patchValue({ foodId: '', quantity: 1, notes: '' });
          this.loadDaily();
        },
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
  }

  protected removeMeal(meal: MealEntry): void {
    this.nutrition.remove(meal.id).subscribe({
      next: () => {
        this.toast.success('Comida eliminada.');
        this.loadDaily();
      },
      error: (error: unknown) => this.toast.error(ApiError.from(error).message),
    });
  }

  protected foodName(foodId: number): string {
    return this.foods().find((food) => food.id === foodId)?.name ?? '';
  }

  protected mealLabel(type: MealType): string {
    return this.mealLabels[type];
  }

  private load(): void {
    this.loading.set(true);
    forkJoin({
      foods: this.nutrition.foods(),
      daily: this.nutrition.daily(this.form.controls.date.value),
    })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: ({ foods, daily }) => {
          this.foods.set(foods);
          this.daily.set(daily);
        },
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
  }

  private loadDaily(): void {
    this.loading.set(true);
    this.nutrition
      .daily(this.form.controls.date.value)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (daily) => this.daily.set(daily),
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
  }
}
