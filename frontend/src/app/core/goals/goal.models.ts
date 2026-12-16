export type GoalMetric = 'BODY_WEIGHT' | 'SESSIONS' | 'EXERCISE_WEIGHT';
export type GoalStatus = 'ACTIVE' | 'COMPLETED' | 'CANCELLED';

export interface Goal {
  id: number;
  title: string;
  metric: GoalMetric;
  exerciseId?: number | null;
  exerciseName?: string | null;
  targetValue: number;
  currentValue: number;
  unit: string;
  progressPercent: number;
  achieved: boolean;
  dueDate?: string | null;
  status: GoalStatus;
  createdAt?: string | null;
}

export interface CreateGoalPayload {
  title: string;
  metric: GoalMetric;
  exerciseId?: number | null;
  targetValue: number;
  unit: string;
  dueDate?: string | null;
}

export interface Achievement {
  code: string;
  title: string;
  description: string;
  earned: boolean;
}

export const METRIC_OPTIONS: { value: GoalMetric; label: string; unit: string }[] = [
  { value: 'SESSIONS', label: 'Sesiones registradas', unit: 'sesiones' },
  { value: 'EXERCISE_WEIGHT', label: 'Carga en un ejercicio', unit: 'kg' },
  { value: 'BODY_WEIGHT', label: 'Peso corporal', unit: 'kg' },
];

export const STATUS_LABELS: Record<GoalStatus, string> = {
  ACTIVE: 'En curso',
  COMPLETED: 'Completada',
  CANCELLED: 'Cancelada',
};
