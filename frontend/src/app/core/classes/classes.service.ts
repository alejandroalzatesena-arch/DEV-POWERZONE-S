import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import {
  ClassBooking,
  ClassSession,
  ClassSessionRequest,
  ClassSessionStatus,
  GroupClass,
  GroupClassRequest,
} from './classes.models';

@Injectable({ providedIn: 'root' })
export class ClassesService {
  private readonly api = inject(ApiService);

  listClasses(): Observable<GroupClass[]> {
    return this.api.get<GroupClass[]>('classes');
  }

  createClass(request: GroupClassRequest): Observable<GroupClass> {
    return this.api.post<GroupClass>('classes', request);
  }

  updateClass(id: number, request: GroupClassRequest): Observable<GroupClass> {
    return this.api.put<GroupClass>(`classes/${id}`, request);
  }

  listSessions(params: { classId?: number; from?: string; to?: string } = {}): Observable<ClassSession[]> {
    return this.api.get<ClassSession[]>('classes/sessions', params);
  }

  createSession(classId: number, request: ClassSessionRequest): Observable<ClassSession> {
    return this.api.post<ClassSession>(`classes/${classId}/sessions`, request);
  }

  updateSession(sessionId: number, request: ClassSessionRequest & { classId?: number }): Observable<ClassSession> {
    return this.api.put<ClassSession>(`classes/sessions/${sessionId}`, request);
  }

  updateSessionStatus(sessionId: number, status: ClassSessionStatus): Observable<ClassSession> {
    return this.api.patch<ClassSession>(`classes/sessions/${sessionId}/status`, { status });
  }

  book(sessionId: number): Observable<ClassBooking> {
    return this.api.post<ClassBooking>(`classes/sessions/${sessionId}/bookings`, {});
  }

  cancelBooking(sessionId: number): Observable<ClassBooking> {
    return this.api.delete<ClassBooking>(`classes/sessions/${sessionId}/bookings/me`);
  }

  myBookings(): Observable<ClassBooking[]> {
    return this.api.get<ClassBooking[]>('me/class-bookings');
  }
}
