import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { LibraryExercise } from './library.models';
import { LibraryService } from './library.service';

const exercise: LibraryExercise = {
  id: 10,
  name: 'Press banca',
  muscleGroup: 'CHEST',
  equipment: 'BARBELL',
  difficulty: 'INTERMEDIATE',
  description: 'Empuje horizontal',
  category: 'STRENGTH',
  tags: 'chest,barbell',
  active: true,
  hasGuide: true,
  videoUrl: null,
};

describe('LibraryService', () => {
  let service: LibraryService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(LibraryService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('envia los filtros del buscador a la API', () => {
    let result: LibraryExercise[] | undefined;
    service.search({ search: 'press', muscleGroup: 'CHEST' }).subscribe((items) => {
      result = items;
    });

    const request = http.expectOne(
      '/api/v1/exercises?search=press&muscleGroup=CHEST',
    );
    expect(request.request.method).toBe('GET');
    request.flush([exercise]);

    expect(result?.[0].name).toBe('Press banca');
  });

  it('consulta la guia de un ejercicio', () => {
    service.guide(10).subscribe();

    const request = http.expectOne('/api/v1/exercises/10/guide');
    expect(request.request.method).toBe('GET');
    request.flush({
      exerciseId: 10,
      overview: 'Empuje horizontal',
      instructions: 'Paso 1',
    });
  });
});
