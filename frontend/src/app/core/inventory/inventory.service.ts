import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import {
  Equipment,
  EquipmentGuide,
  EquipmentRequest,
  GuideRequest,
  MaintenanceAlert,
  MaintenanceLog,
  MaintenanceRequest,
} from './inventory.models';

@Injectable({ providedIn: 'root' })
export class InventoryService {
  private readonly api = inject(ApiService);

  list(params: { status?: string; type?: string; q?: string } = {}): Observable<Equipment[]> {
    return this.api.get<Equipment[]>('inventory', params);
  }

  get(id: number): Observable<Equipment> {
    return this.api.get<Equipment>(`inventory/${id}`);
  }

  byQr(token: string): Observable<Equipment> {
    return this.api.get<Equipment>(`inventory/qr/${encodeURIComponent(token)}`);
  }

  create(request: EquipmentRequest): Observable<Equipment> {
    return this.api.post<Equipment>('inventory', request);
  }

  update(id: number, request: EquipmentRequest): Observable<Equipment> {
    return this.api.put<Equipment>(`inventory/${id}`, request);
  }

  updateStatus(id: number, status: string, nextMaintenanceDate?: string | null): Observable<Equipment> {
    return this.api.patch<Equipment>(`inventory/${id}/status`, { status, nextMaintenanceDate });
  }

  delete(id: number): Observable<void> {
    return this.api.delete<void>(`inventory/${id}`);
  }

  alerts(days = 7): Observable<MaintenanceAlert[]> {
    return this.api.get<MaintenanceAlert[]>('inventory/alerts', { days });
  }

  maintenance(id: number): Observable<MaintenanceLog[]> {
    return this.api.get<MaintenanceLog[]>(`inventory/${id}/maintenance`);
  }

  recordMaintenance(id: number, request: MaintenanceRequest): Observable<MaintenanceLog> {
    return this.api.post<MaintenanceLog>(`inventory/${id}/maintenance`, request);
  }

  guide(id: number): Observable<EquipmentGuide> {
    return this.api.get<EquipmentGuide>(`inventory/${id}/guide`);
  }

  saveGuide(id: number, request: GuideRequest): Observable<EquipmentGuide> {
    return this.api.put<EquipmentGuide>(`inventory/${id}/guide`, request);
  }
}
