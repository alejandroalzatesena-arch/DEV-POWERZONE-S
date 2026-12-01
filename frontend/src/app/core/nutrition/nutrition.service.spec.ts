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

  it('guarda el objetivo diario', () => {
    service
      .saveTarget({ calories: 2200, proteinG: 150, carbsG: 250, fatG: 70 })
      .subscribe();

    const request = http.expectOne('/api/v1/nutrition/target');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body.calories).toBe(2200);
    request.flush({
      userId: 5,
      calories: 2200,
      proteinG: 150,
      carbsG: 250,
      fatG: 70,
    });
  });

  it('consulta el objetivo y crea alimentos personalizados', () => {
    service.target().subscribe();
    http.expectOne('/api/v1/nutrition/target').flush({
      userId: 5,
      calories: 2200,
      proteinG: 150,
      carbsG: 250,
      fatG: 70,
    });

    service
      .createFood({ name: 'Batido casero', serving: '1 vaso', calories: 320 })
      .subscribe();

    const request = http.expectOne('/api/v1/nutrition/foods');
    expect(request.request.method).toBe('POST');
    expect(request.request.body.name).toBe('Batido casero');
    request.flush({
      id: 90,
      name: 'Batido casero',
      category: 'CUSTOM',
      serving: '1 vaso',
      calories: 320,
      proteinG: 30,
      carbsG: 20,
      fatG: 12,
      active: true,
    });
  });
});
