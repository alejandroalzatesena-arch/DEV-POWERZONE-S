import { Component, OnInit, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize, forkJoin } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import {
  CreateFoodPayload,
  CreateMealPayload,
  DailyNutrition,
  Food,
  MEAL_LABELS,
  MEAL_OPTIONS,
  MealEntry,
  MealType,
  NutritionTarget,
  NutritionTargetPayload,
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
  protected readonly savingTarget = signal(false);
  protected readonly savingFood = signal(false);
  protected readonly showFoodForm = signal(false);
  protected readonly errorMessage = signal('');

  protected readonly today = new Date().toISOString().slice(0, 10);

  protected readonly form = this.fb.group({
    date: [this.today, [Validators.required]],
    mealType: ['BREAKFAST' as MealType, [Validators.required]],
    foodId: ['', [Validators.required]],
    quantity: [1, [Validators.required, Validators.min(0.1), Validators.max(20)]],
    notes: [''],
  });

  protected readonly targetForm = this.fb.group({
    calories: [2200, [Validators.required, Validators.min(500), Validators.max(20000)]],
    proteinG: [150, [Validators.required, Validators.min(0), Validators.max(1000)]],
    carbsG: [250, [Validators.required, Validators.min(0), Validators.max(2000)]],
    fatG: [70, [Validators.required, Validators.min(0), Validators.max(1000)]],
  });

  protected readonly foodForm = this.fb.group({
    name: ['', [Validators.required]],
    serving: ['100 g', [Validators.required]],
    calories: [0, [Validators.required, Validators.min(0), Validators.max(5000)]],
    proteinG: [0, [Validators.required, Validators.min(0), Validators.max(500)]],
    carbsG: [0, [Validators.required, Validators.min(0), Validators.max(500)]],
    fatG: [0, [Validators.required, Validators.min(0), Validators.max(500)]],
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

  protected saveTarget(): void {
    if (this.targetForm.invalid || this.savingTarget()) {
      this.targetForm.markAllAsTouched();
      return;
    }
    const value = this.targetForm.getRawValue();
    const payload: NutritionTargetPayload = {
      calories: Number(value.calories),
      proteinG: Number(value.proteinG),
      carbsG: Number(value.carbsG),
      fatG: Number(value.fatG),
    };
    this.savingTarget.set(true);
    this.nutrition
      .saveTarget(payload)
      .pipe(finalize(() => this.savingTarget.set(false)))
      .subscribe({
        next: (target) => {
          this.applyTarget(target);
          this.toast.success('Objetivo nutricional actualizado.');
          this.loadDaily();
        },
        error: (error: unknown) => this.toast.error(ApiError.from(error).message),
      });
  }

  protected createFood(): void {
    if (this.foodForm.invalid || this.savingFood()) {
      this.foodForm.markAllAsTouched();
      return;
    }
    const value = this.foodForm.getRawValue();
    const payload: CreateFoodPayload = {
      name: value.name.trim(),
      serving: value.serving.trim(),
      calories: Number(value.calories),
      proteinG: Number(value.proteinG),
      carbsG: Number(value.carbsG),
      fatG: Number(value.fatG),
    };
    this.savingFood.set(true);
    this.nutrition
      .createFood(payload)
      .pipe(finalize(() => this.savingFood.set(false)))
      .subscribe({
        next: (food) => {
          this.foods.update((foods) => [...foods, food]);
          this.toast.success('Alimento agregado a tu catalogo.');
          this.foodForm.reset({
            name: '',
            serving: '100 g',
            calories: 0,
            proteinG: 0,
            carbsG: 0,
            fatG: 0,
          });
          this.showFoodForm.set(false);
        },
        error: (error: unknown) => this.toast.error(ApiError.from(error).message),
      });
  }

  /** Porcentaje consumido sobre el objetivo, acotado a 100 para la barra. */
  protected targetPercent(value: number, target?: number | null): number {
    if (!target || target <= 0) {
      return 0;
    }
    return Math.min(100, Math.round((Number(value) / Number(target)) * 100));
  }

  protected targetLabel(value: number, target?: number | null): string {
    return target ? `${value} / ${target}` : `${value}`;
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
          this.applyTarget(daily.target ?? null);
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
        next: (daily) => {
          this.daily.set(daily);
          this.applyTarget(daily.target ?? null);
        },
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
  }

  private applyTarget(target: NutritionTarget | null): void {
    if (!target) {
      return;
    }
    this.targetForm.patchValue({
      calories: target.calories,
      proteinG: Number(target.proteinG),
      carbsG: Number(target.carbsG),
      fatG: Number(target.fatG),
    });
  }
}
