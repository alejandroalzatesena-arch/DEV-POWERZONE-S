import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { GoalService } from './goal.service';

describe('GoalService', () => {
  let service: GoalService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(GoalService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('crea una meta y devuelve el avance calculado', () => {
    let achieved = false;
    service
      .create({ title: '10 sesiones', metric: 'SESSIONS', targetValue: 10, unit: 'sesiones' })
      .subscribe((goal) => (achieved = goal.achieved));

    const request = http.expectOne('/api/v1/goals');
    expect(request.request.method).toBe('POST');
    request.flush({
      id: 1,
      title: '10 sesiones',
      metric: 'SESSIONS',
      targetValue: 10,
      currentValue: 10,
      unit: 'sesiones',
      progressPercent: 100,
      achieved: true,
      status: 'ACTIVE',
    });

    expect(achieved).toBe(true);
  });

  it('consulta los logros', () => {
    service.achievements().subscribe();
    const request = http.expectOne('/api/v1/goals/achievements');
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });
});
