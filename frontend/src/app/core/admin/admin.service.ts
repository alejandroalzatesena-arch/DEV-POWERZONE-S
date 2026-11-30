import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import { AdminKpiResponse } from './admin.models';

@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly api = inject(ApiService);
  kpis(): Observable<AdminKpiResponse> { return this.api.get<AdminKpiResponse>('admin/kpis'); }
}
