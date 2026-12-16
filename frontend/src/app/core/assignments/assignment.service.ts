import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import { Assignment, CreateAssignmentPayload } from './assignment.models';

/** Asignacion de rutinas a miembros (personal del gimnasio). */
@Injectable({ providedIn: 'root' })
export class AssignmentService {
  private readonly api = inject(ApiService);

  list(userId?: number): Observable<Assignment[]> {
    return this.api.get<Assignment[]>('assignments', { userId });
  }

  create(payload: CreateAssignmentPayload): Observable<Assignment> {
    return this.api.post<Assignment>('assignments', payload);
  }

  remove(assignmentId: number): Observable<void> {
    return this.api.delete<void>(`assignments/${assignmentId}`);
  }
}
