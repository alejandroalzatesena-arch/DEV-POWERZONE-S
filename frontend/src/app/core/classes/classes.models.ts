export type GroupClassStatus = 'ACTIVE' | 'INACTIVE';
export type ClassSessionStatus = 'SCHEDULED' | 'CANCELLED' | 'COMPLETED';
export type BookingStatus = 'BOOKED' | 'CANCELLED';

export interface GroupClass {
  id: number;
  name: string;
  description: string | null;
  trainerId: number | null;
  location: string | null;
  capacity: number;
  status: GroupClassStatus;
  createdAt: string | null;
}

export interface ClassSession {
  id: number;
  classId: number;
  className: string;
  location: string | null;
  trainerId: number | null;
  trainerName: string | null;
  startsAt: string;
  endsAt: string;
  capacity: number;
  bookedCount: number;
  availableSpots: number;
  bookedByMe: boolean;
  myBookingId: number | null;
  status: ClassSessionStatus;
  notes: string | null;
}

export interface ClassBooking {
  id: number;
  sessionId: number;
  userId: number;
  status: BookingStatus;
  bookedAt: string;
  cancelledAt: string | null;
  className: string;
  location: string | null;
  startsAt: string;
  endsAt: string;
}

export interface GroupClassRequest {
  name: string;
  description?: string | null;
  trainerId?: number | null;
  location?: string | null;
  capacity: number;
  status?: GroupClassStatus;
}

export interface ClassSessionRequest {
  trainerId?: number | null;
  startsAt: string;
  endsAt: string;
  capacity: number;
  notes?: string | null;
  status?: ClassSessionStatus;
}

export function sessionStatusLabel(status: ClassSessionStatus): string {
  switch (status) {
    case 'SCHEDULED':
      return 'Programada';
    case 'CANCELLED':
      return 'Cancelada';
    case 'COMPLETED':
      return 'Completada';
  }
}

export function sessionStatusTone(status: ClassSessionStatus): 'info' | 'danger' | 'success' {
  switch (status) {
    case 'SCHEDULED':
      return 'info';
    case 'CANCELLED':
      return 'danger';
    case 'COMPLETED':
      return 'success';
  }
}
