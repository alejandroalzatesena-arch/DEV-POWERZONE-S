import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';
import { Gym, GymConfigRequest, GymRequest } from './gym.models';

@Injectable({ providedIn: 'root' })
export class GymsService {
  private readonly api = inject(ApiService);

  current(): Observable<Gym> {
    return this.api.get<Gym>('gyms/current');
  }

  updateCurrent(payload: GymConfigRequest): Observable<Gym> {
    return this.api.put<Gym>('gyms/current', payload);
  }

  list(): Observable<Gym[]> {
    return this.api.get<Gym[]>('gyms');
  }

  create(payload: GymRequest): Observable<Gym> {
    return this.api.post<Gym>('gyms', payload);
  }

  update(id: number, payload: GymRequest): Observable<Gym> {
    return this.api.put<Gym>(`gyms/${id}`, payload);
  }
}
