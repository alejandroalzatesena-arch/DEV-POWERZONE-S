import { Component, OnInit, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { ApiError } from '../../core/api/api-error';
import {
  CATEGORY_LABELS,
  DIFFICULTY_OPTIONS,
  EQUIPMENT_OPTIONS,
  ExerciseGuide,
  LibraryExercise,
  MUSCLE_OPTIONS,
} from '../../core/library/library.models';
import { LibraryService } from '../../core/library/library.service';
import {
  equipmentLabel,
  muscleLabel,
} from '../../core/routines/routine.models';
import { PzBadge } from '../../shared/ui/badge/pz-badge';
import { PzButton } from '../../shared/ui/button/pz-button';
import { PzCard } from '../../shared/ui/card/pz-card';
import { PzEmptyState } from '../../shared/ui/empty-state/pz-empty-state';

const DIFFICULTY_LABELS: Record<string, string> = {
  BEGINNER: 'Principiante',
  INTERMEDIATE: 'Intermedio',
  ADVANCED: 'Avanzado',
};

@Component({
  selector: 'pz-library',
  imports: [ReactiveFormsModule, PzCard, PzButton, PzBadge, PzEmptyState],
  templateUrl: './pz-library.html',
  styleUrl: './pz-library.scss',
})
export class PzLibrary implements OnInit {
  private readonly library = inject(LibraryService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly muscleOptions = MUSCLE_OPTIONS;
  protected readonly equipmentOptions = EQUIPMENT_OPTIONS;
  protected readonly difficultyOptions = DIFFICULTY_OPTIONS;
  protected readonly categoryLabels = CATEGORY_LABELS;

  protected readonly exercises = signal<LibraryExercise[]>([]);
  protected readonly loading = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly selected = signal<LibraryExercise | null>(null);
  protected readonly guide = signal<ExerciseGuide | null>(null);
  protected readonly guideError = signal('');
  protected readonly loadingGuide = signal(false);

  protected readonly form = this.fb.group({
    search: [''],
    muscleGroup: [''],
    equipment: [''],
    difficulty: [''],
  });

  ngOnInit(): void {
    this.load();
  }

  protected applyFilters(): void {
    this.load();
  }

  protected clearFilters(): void {
    this.form.reset({
      search: '',
      muscleGroup: '',
      equipment: '',
      difficulty: '',
    });
    this.load();
  }

  protected openGuide(exercise: LibraryExercise): void {
    this.selected.set(exercise);
    this.guide.set(null);
    this.guideError.set('');
    if (!exercise.hasGuide) {
      this.guideError.set('Este ejercicio todavía no tiene una guía disponible.');
      return;
    }

    this.loadingGuide.set(true);
    this.library
      .guide(exercise.id)
      .pipe(finalize(() => this.loadingGuide.set(false)))
      .subscribe({
        next: (guide) => this.guide.set(guide),
        error: (error: unknown) => this.guideError.set(ApiError.from(error).message),
      });
  }

  protected closeGuide(): void {
    this.selected.set(null);
    this.guide.set(null);
    this.guideError.set('');
  }

  protected muscle(value: string): string {
    return muscleLabel(value);
  }

  protected equipment(value: string): string {
    return equipmentLabel(value);
  }

  protected difficulty(value: string): string {
    return DIFFICULTY_LABELS[value] ?? value;
  }

  private load(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.library
      .search(this.form.getRawValue())
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (exercises) => this.exercises.set(exercises),
        error: (error: unknown) => this.errorMessage.set(ApiError.from(error).message),
      });
  }
}
