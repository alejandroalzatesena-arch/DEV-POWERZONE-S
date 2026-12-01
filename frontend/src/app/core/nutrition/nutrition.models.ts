export type MealType = 'BREAKFAST' | 'LUNCH' | 'DINNER' | 'SNACK';

export interface Food {
  id: number;
  name: string;
  category: string;
  serving: string;
  calories: number;
  proteinG: number;
  carbsG: number;
  fatG: number;
  active: boolean;
}

export interface MealEntry {
  id: number;
  entryDate: string;
  mealType: MealType;
  foodId: number;
  foodName: string;
  serving: string;
  quantity: number;
  calories: number;
  proteinG: number;
  carbsG: number;
  fatG: number;
  notes?: string | null;
}

export interface DailyNutrition {
  date: string;
  calories: number;
  proteinG: number;
  carbsG: number;
  fatG: number;
  target?: NutritionTarget | null;
  entries: MealEntry[];
}

export interface NutritionTarget {
  userId: number;
  calories: number;
  proteinG: number;
  carbsG: number;
  fatG: number;
}

export interface NutritionTargetPayload {
  calories: number;
  proteinG?: number | null;
  carbsG?: number | null;
  fatG?: number | null;
}

export interface CreateFoodPayload {
  name: string;
  category?: string | null;
  serving: string;
  calories: number;
  proteinG?: number | null;
  carbsG?: number | null;
  fatG?: number | null;
}

export interface CreateMealPayload {
  entryDate?: string | null;
  mealType: MealType;
  foodId: number;
  quantity: number;
  notes?: string | null;
}

export const MEAL_LABELS: Record<MealType, string> = {
  BREAKFAST: 'Desayuno',
  LUNCH: 'Almuerzo',
  DINNER: 'Cena',
  SNACK: 'Snack',
};

export const MEAL_OPTIONS: { value: MealType; label: string }[] = [
  { value: 'BREAKFAST', label: 'Desayuno' },
  { value: 'LUNCH', label: 'Almuerzo' },
  { value: 'DINNER', label: 'Cena' },
  { value: 'SNACK', label: 'Snack' },
];
