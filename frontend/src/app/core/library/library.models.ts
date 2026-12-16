export interface LibraryExercise {
  id: number;
  name: string;
  muscleGroup: string;
  equipment: string;
  difficulty: string;
  description?: string | null;
  category: string;
  tags?: string | null;
  active: boolean;
  hasGuide: boolean;
  videoUrl?: string | null;
}

export interface ExerciseGuide {
  exerciseId: number;
  overview: string;
  instructions: string;
  commonMistakes?: string | null;
  videoUrl?: string | null;
}

export interface LibraryFilters {
  search?: string;
  muscleGroup?: string;
  equipment?: string;
  difficulty?: string;
  category?: string;
}

export const MUSCLE_OPTIONS = [
  { value: '', label: 'Todos los musculos' },
  { value: 'CHEST', label: 'Pecho' },
  { value: 'BACK', label: 'Espalda' },
  { value: 'LEGS', label: 'Pierna' },
  { value: 'SHOULDERS', label: 'Hombro' },
  { value: 'ARMS', label: 'Brazo' },
  { value: 'CORE', label: 'Core' },
  { value: 'FULL_BODY', label: 'Cuerpo completo' },
  { value: 'CARDIO', label: 'Cardio' },
] as const;

export const EQUIPMENT_OPTIONS = [
  { value: '', label: 'Todo el equipo' },
  { value: 'BARBELL', label: 'Barra' },
  { value: 'DUMBBELL', label: 'Mancuernas' },
  { value: 'CABLE', label: 'Polea' },
  { value: 'MACHINE', label: 'Maquina' },
  { value: 'BODYWEIGHT', label: 'Peso corporal' },
  { value: 'KETTLEBELL', label: 'Kettlebell' },
] as const;

export const DIFFICULTY_OPTIONS = [
  { value: '', label: 'Todos los niveles' },
  { value: 'BEGINNER', label: 'Principiante' },
  { value: 'INTERMEDIATE', label: 'Intermedio' },
  { value: 'ADVANCED', label: 'Avanzado' },
] as const;

export const CATEGORY_LABELS: Record<string, string> = {
  STRENGTH: 'Fuerza',
  CARDIO: 'Cardio',
  FUNCTIONAL: 'Funcional',
  CORE: 'Core',
};
