import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import {
  AccessAttempt,
  AccessDecision,
  AccessDevice,
  AttendanceSession,
  Occupancy,
  OccupancyAggregates,
  OccupancyPoint,
  QrResponse,
  ReconcileOccupancyResponse,
} from './access.models';

@Injectable({ providedIn: 'root' })
export class AccessService {
  private readonly api = inject(ApiService);

  myQr(): Observable<QrResponse> {
    return this.api.get<QrResponse>('me/access-qr');
  }

  validate(token: string, deviceCode?: string): Observable<AccessDecision> {
    return this.api.post<AccessDecision>('access/validate', {
      token,
      deviceCode: deviceCode?.trim() || null,
    });
  }

  attempts(params: { userId?: number; result?: string; from?: string; to?: string; limit?: number } = {}): Observable<AccessAttempt[]> {
    return this.api.get<AccessAttempt[]>('access/attempts', params);
  }

  devices(): Observable<AccessDevice[]> {
    return this.api.get<AccessDevice[]>('access/devices');
  }

  createDevice(name: string, code: string): Observable<AccessDevice> {
    return this.api.post<AccessDevice>('access/devices', { name, code });
  }

  setDeviceActive(id: number, active: boolean): Observable<AccessDevice> {
    return this.api.patch<AccessDevice>(`access/devices/${id}?active=${active}`, {});
  }

  attendance(params: { userId?: number; from?: string; to?: string; limit?: number } = {}): Observable<AttendanceSession[]> {
    return this.api.get<AttendanceSession[]>('attendance', params);
  }

  occupancy(): Observable<Occupancy> {
    return this.api.get<Occupancy>('attendance/occupancy');
  }

  occupancyHistory(from?: string, to?: string): Observable<OccupancyPoint[]> {
    return this.api.get<OccupancyPoint[]>('attendance/occupancy/history', { from, to });
  }

  occupancyAggregates(
    params: { from?: string; to?: string; granularity?: 'hour' | 'day' } = {},
  ): Observable<OccupancyAggregates> {
    return this.api.get<OccupancyAggregates>('attendance/occupancy/aggregates', params);
  }

  reconcileOccupancy(closeBefore?: string): Observable<ReconcileOccupancyResponse> {
    return this.api.post<ReconcileOccupancyResponse>('attendance/occupancy/reconcile', {
      closeBefore: closeBefore ?? null,
    });
  }
}
