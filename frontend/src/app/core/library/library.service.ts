import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import {
  ExerciseGuide,
  LibraryExercise,
  LibraryFilters,
} from './library.models';

/** Catalogo global de ejercicios, buscador y guias multimedia. */
@Injectable({ providedIn: 'root' })
export class LibraryService {
  private readonly api = inject(ApiService);

  search(filters: LibraryFilters = {}): Observable<LibraryExercise[]> {
    return this.api.get<LibraryExercise[]>('exercises', {
      search: filters.search,
      muscleGroup: filters.muscleGroup,
      equipment: filters.equipment,
      difficulty: filters.difficulty,
      category: filters.category,
    });
  }

  categories(): Observable<string[]> {
    return this.api.get<string[]>('exercises/categories');
  }

  detail(exerciseId: number): Observable<LibraryExercise> {
    return this.api.get<LibraryExercise>(`exercises/${exerciseId}`);
  }

  guide(exerciseId: number): Observable<ExerciseGuide> {
    return this.api.get<ExerciseGuide>(`exercises/${exerciseId}/guide`);
  }
}
