import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import {
  CreateFoodPayload,
  CreateMealPayload,
  DailyNutrition,
  Food,
  MealEntry,
  NutritionTarget,
  NutritionTargetPayload,
} from './nutrition.models';

/** Catalogo de alimentos y registro diario de comidas. */
@Injectable({ providedIn: 'root' })
export class NutritionService {
  private readonly api = inject(ApiService);

  foods(search?: string): Observable<Food[]> {
    return this.api.get<Food[]>('nutrition/foods', { search });
  }

  createFood(payload: CreateFoodPayload): Observable<Food> {
    return this.api.post<Food>('nutrition/foods', payload);
  }

  target(): Observable<NutritionTarget | null> {
    return this.api.get<NutritionTarget | null>('nutrition/target');
  }

  saveTarget(payload: NutritionTargetPayload): Observable<NutritionTarget> {
    return this.api.put<NutritionTarget>('nutrition/target', payload);
  }

  daily(date?: string): Observable<DailyNutrition> {
    return this.api.get<DailyNutrition>('nutrition/daily', { date });
  }

  register(payload: CreateMealPayload): Observable<MealEntry> {
    return this.api.post<MealEntry>('nutrition/meals', payload);
  }

  remove(mealId: number): Observable<void> {
    return this.api.delete<void>(`nutrition/meals/${mealId}`);
  }
}
