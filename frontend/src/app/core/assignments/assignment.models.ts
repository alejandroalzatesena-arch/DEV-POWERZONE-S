export type AssignmentStatus = 'ACTIVE' | 'REPLACED' | 'REMOVED';

export interface Assignment {
  id: number;
  gymId: number;
  routineId: number;
  routineName: string;
  userId: number;
  memberName: string;
  assignedBy?: number | null;
  assignedByName?: string | null;
  status: AssignmentStatus;
  notes?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreateAssignmentPayload {
  routineId: number;
  userId: number;
  notes?: string | null;
}
