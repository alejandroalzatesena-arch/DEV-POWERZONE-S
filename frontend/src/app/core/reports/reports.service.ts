import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import { RevenueReportRow, RoutineUsageRow, UserReportRow } from './report.models';

@Injectable({ providedIn: 'root' })
export class ReportsService {
  private readonly api = inject(ApiService);

  revenue(from?: string, to?: string): Observable<RevenueReportRow[]> {
    return this.api.get<RevenueReportRow[]>('reports/revenue', { from, to });
  }
  users(from?: string, to?: string): Observable<UserReportRow[]> {
    return this.api.get<UserReportRow[]>('reports/users', { from, to });
  }
  routines(): Observable<RoutineUsageRow[]> {
    return this.api.get<RoutineUsageRow[]>('reports/routines');
  }
  export(type: 'revenue' | 'users' | 'routines', format: 'csv' | 'pdf' | 'xlsx', from?: string, to?: string) {
    return this.api.download(`reports/export?type=${type}&format=${format}${from ? `&from=${from}` : ''}${to ? `&to=${to}` : ''}`);
  }
}
