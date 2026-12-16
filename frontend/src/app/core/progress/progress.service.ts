import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import {
  ChartPoint,
  Insight,
  ProgressEntry,
  ProgressQuery,
  ProgressStats,
  ProgressSummary,
  RegisterProgressPayload,
  WeightEntry,
  WeightPayload,
} from './progress.models';

/** Historial y resumen de cargas del usuario autenticado. */
@Injectable({ providedIn: 'root' })
export class ProgressService {
  private readonly api = inject(ApiService);

  register(payload: RegisterProgressPayload): Observable<ProgressEntry> {
    return this.api.post<ProgressEntry>('progress', payload);
  }

  list(query: ProgressQuery = {}): Observable<ProgressEntry[]> {
    return this.api.get<ProgressEntry[]>('progress', {
      exerciseId: query.exerciseId,
      from: query.from,
      to: query.to,
    });
  }

  summary(): Observable<ProgressSummary[]> {
    return this.api.get<ProgressSummary[]>('progress/summary');
  }

  charts(query: ProgressQuery = {}): Observable<ChartPoint[]> {
    return this.api.get<ChartPoint[]>('progress/charts', {
      exerciseId: query.exerciseId,
      from: query.from,
      to: query.to,
    });
  }

  stats(exerciseId: number): Observable<ProgressStats> {
    return this.api.get<ProgressStats>(`progress/stats/${exerciseId}`);
  }

  insights(): Observable<Insight[]> {
    return this.api.get<Insight[]>('progress/insights');
  }

  weights(limit = 90): Observable<WeightEntry[]> {
    return this.api.get<WeightEntry[]>('progress/weights', { limit });
  }

  registerWeight(payload: WeightPayload): Observable<WeightEntry> {
    return this.api.post<WeightEntry>('progress/weights', payload);
  }
}
