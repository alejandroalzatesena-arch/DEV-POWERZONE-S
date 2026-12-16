export interface QrResponse {
  token: string;
  expiresAt: string;
  credentialId: number;
}

export interface Occupancy {
  current: number;
  maxCapacity: number;
  percent: number;
  level: 'DISPONIBLE' | 'ALTO' | 'LLENO' | 'EXCEDIDO' | 'SIN_LIMITE';
}

export interface AccessDecision {
  allowed: boolean;
  result: 'ALLOW' | 'DENY';
  reason: string;
  message: string;
  userId: number | null;
  memberName: string | null;
  membershipState: string | null;
  attendanceState: string | null;
  attendanceSince: string | null;
  occupancy: Occupancy | null;
}

export interface AccessDevice {
  id: number;
  name: string;
  code: string;
  active: boolean;
  lastSeenAt: string | null;
  createdAt: string | null;
}

export interface AccessAttempt {
  id: number;
  userId: number | null;
  memberName: string | null;
  deviceId: number | null;
  deviceName: string | null;
  result: 'ALLOW' | 'DENY';
  reason: string | null;
  source: string | null;
  occurredAt: string;
}

export interface AttendanceSession {
  id: number;
  userId: number;
  memberName: string;
  checkInAt: string;
  checkOutAt: string | null;
  minutes: number | null;
}

export interface OccupancyPoint {
  bucket: string;
  entries: number;
  exits: number;
  occupancy: number;
}

export interface OccupancyBucket {
  bucket: string;
  entries: number;
  exits: number;
  uniqueMembers: number;
  occupancy: number;
}

export interface OccupancyAggregates {
  from: string;
  to: string;
  granularity: 'hour' | 'day';
  totalEntries: number;
  totalExits: number;
  uniqueMembers: number;
  peakOccupancy: number;
  averageOccupancy: number;
  buckets: OccupancyBucket[];
}

export interface ReconcileOccupancyResponse {
  closedSessions: number;
  closedBefore: string;
  occupancy: Occupancy;
  reconciledAt: string;
}

export function occupancyTone(level: Occupancy['level'] | undefined): 'success' | 'warning' | 'danger' | 'info' | 'neutral' {
  switch (level) {
    case 'DISPONIBLE':
      return 'success';
    case 'ALTO':
      return 'warning';
    case 'LLENO':
    case 'EXCEDIDO':
      return 'danger';
    case 'SIN_LIMITE':
      return 'info';
    default:
      return 'neutral';
  }
}

export function occupancyLabel(level: Occupancy['level'] | undefined): string {
  switch (level) {
    case 'DISPONIBLE':
      return 'Disponible';
    case 'ALTO':
      return 'Aforo alto';
    case 'LLENO':
      return 'Lleno';
    case 'EXCEDIDO':
      return 'Excedido';
    case 'SIN_LIMITE':
      return 'Sin limite';
    default:
      return 'Sin datos';
  }
}
