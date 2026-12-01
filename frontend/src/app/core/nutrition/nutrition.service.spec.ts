import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { NutritionService } from './nutrition.service';

describe('NutritionService', () => {
  let service: NutritionService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(NutritionService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('registra una comida del dia', () => {
    let calories = 0;
    service
      .register({ mealType: 'LUNCH', foodId: 3, quantity: 1.5 })
      .subscribe((meal) => (calories = meal.calories));

    const request = http.expectOne('/api/v1/nutrition/meals');
    expect(request.request.method).toBe('POST');
    expect(request.request.body.foodId).toBe(3);
    request.flush({
      id: 11,
      entryDate: '2026-11-30',
      mealType: 'LUNCH',
      foodId: 3,
      foodName: 'Pechuga de pollo',
      serving: '100 g',
      quantity: 1.5,
      calories: 248,
      proteinG: 46.5,
      carbsG: 0,
      fatG: 5.4,
    });

    expect(calories).toBe(248);
  });

  it('consulta el resumen diario con la fecha', () => {
    service.daily('2026-11-30').subscribe();
    const request = http.expectOne('/api/v1/nutrition/daily?date=2026-11-30');
    expect(request.request.method).toBe('GET');
    request.flush({
      date: '2026-11-30',
      calories: 0,
      proteinG: 0,
      carbsG: 0,
      fatG: 0,
      entries: [],
    });
  });
});
