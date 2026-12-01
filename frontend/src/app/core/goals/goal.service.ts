import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import {
  Achievement,
  CreateGoalPayload,
  Goal,
  GoalStatus,
} from './goal.models';

/** Metas personales y logros del usuario autenticado. */
@Injectable({ providedIn: 'root' })
export class GoalService {
  private readonly api = inject(ApiService);

  list(userId?: number): Observable<Goal[]> {
    return this.api.get<Goal[]>('goals', { userId });
  }

  create(payload: CreateGoalPayload): Observable<Goal> {
    return this.api.post<Goal>('goals', payload);
  }

  updateStatus(goalId: number, status: GoalStatus): Observable<Goal> {
    return this.api.patch<Goal>(`goals/${goalId}/status`, { status });
  }

  remove(goalId: number): Observable<void> {
    return this.api.delete<void>(`goals/${goalId}`);
  }

  achievements(): Observable<Achievement[]> {
    return this.api.get<Achievement[]>('goals/achievements');
  }
}
