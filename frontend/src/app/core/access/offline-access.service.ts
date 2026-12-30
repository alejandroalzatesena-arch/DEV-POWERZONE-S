import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from '../api/api.service';

export interface OfflineAttempt {
  clientId: string;
  token: string;
  deviceCode: string | null;
  occurredAt: string;
}

export interface OfflineSyncItem {
  clientId: string;
  allowed: boolean;
  result: string;
  reason: string | null;
  message: string;
  memberName: string | null;
  alreadySynced: boolean;
}

export interface OfflineSyncResult {
  received: number;
  allowed: number;
  denied: number;
  alreadySynced: number;
  items: OfflineSyncItem[];
}

/** Cola local persistente de intentos capturados sin conexion (PPP-242). */
@Injectable({ providedIn: 'root' })
export class OfflineAccessService {
  private readonly api = inject(ApiService);
  private readonly maxItems = 100;

  private key(gymId: number): string {
    return `powerzone.offline.access.${gymId}`;
  }

  pending(gymId: number): OfflineAttempt[] {
    try {
      const raw = localStorage.getItem(this.key(gymId));
      if (!raw) return [];
      const parsed = JSON.parse(raw);
      return Array.isArray(parsed) ? parsed : [];
    } catch {
      return [];
    }
  }

  enqueue(gymId: number, token: string, deviceCode: string | null): OfflineAttempt {
    const entry: OfflineAttempt = {
      clientId: this.newClientId(),
      token,
      deviceCode: deviceCode?.trim() || null,
      occurredAt: new Date().toISOString(),
    };
    const queue = [...this.pending(gymId), entry].slice(-this.maxItems);
    localStorage.setItem(this.key(gymId), JSON.stringify(queue));
    return entry;
  }

  removeSynced(gymId: number, clientIds: string[]): void {
    const done = new Set(clientIds);
    const remaining = this.pending(gymId).filter((item) => !done.has(item.clientId));
    if (remaining.length) {
      localStorage.setItem(this.key(gymId), JSON.stringify(remaining));
    } else {
      localStorage.removeItem(this.key(gymId));
    }
  }

  clear(gymId: number): void {
    localStorage.removeItem(this.key(gymId));
  }

  sync(gymId: number, attempts: OfflineAttempt[]): Observable<OfflineSyncResult> {
    return this.api.post<OfflineSyncResult>('access/offline-sync', { attempts });
  }

  private newClientId(): string {
    if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
      return crypto.randomUUID();
    }
    return `${Date.now()}-${Math.random().toString(36).slice(2, 12)}`;
  }
}
