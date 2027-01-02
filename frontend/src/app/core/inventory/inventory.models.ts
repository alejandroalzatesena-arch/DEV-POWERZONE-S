export type EquipmentType = 'CARDIO' | 'STRENGTH' | 'FUNCTIONAL' | 'FREE_WEIGHT' | 'OTHER';
export type EquipmentStatus = 'OPERATIVE' | 'MAINTENANCE' | 'OUT_OF_SERVICE';
export type GuideStatus = 'DRAFT' | 'PUBLISHED';

export interface Equipment {
  id: number;
  gymId: number;
  code: string;
  qrToken: string;
  qrPayload: string;
  name: string;
  type: EquipmentType;
  location: string;
  purchaseDate: string | null;
  status: EquipmentStatus;
  nextMaintenanceDate: string | null;
  notes: string | null;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface EquipmentRequest {
  code: string;
  name: string;
  type: EquipmentType;
  location: string;
  purchaseDate?: string | null;
  status?: EquipmentStatus;
  nextMaintenanceDate?: string | null;
  notes?: string | null;
}

export interface MaintenanceLog {
  id: number;
  gymId: number;
  equipmentId: number;
  maintenanceDate: string;
  technician: string;
  description: string;
  cost: string;
  createdAt: string | null;
}

export interface MaintenanceRequest {
  maintenanceDate?: string;
  technician: string;
  description: string;
  cost?: number | null;
  status?: EquipmentStatus;
  nextMaintenanceDate?: string | null;
}

export interface EquipmentGuide {
  id: number;
  gymId: number;
  equipmentId: number;
  instructions: string;
  settingsRecommended: string | null;
  safetyTips: string;
  commonMistakes: string | null;
  videoUrl: string | null;
  status: GuideStatus;
  exerciseIds: number[];
  createdAt: string | null;
  updatedAt: string | null;
}

export interface GuideRequest {
  instructions: string;
  settingsRecommended?: string | null;
  safetyTips: string;
  commonMistakes?: string | null;
  videoUrl?: string | null;
  status?: GuideStatus;
  exerciseIds?: number[];
}

export interface MaintenanceAlert {
  equipmentId: number;
  code: string;
  name: string;
  location: string;
  status: EquipmentStatus;
  nextMaintenanceDate: string;
  daysUntilDue: number;
  reason: string;
}

export const EQUIPMENT_TYPE_LABELS: Record<EquipmentType, string> = {
  CARDIO: 'Cardio',
  STRENGTH: 'Fuerza',
  FUNCTIONAL: 'Funcional',
  FREE_WEIGHT: 'Peso libre',
  OTHER: 'Otro',
};

export const EQUIPMENT_STATUS_LABELS: Record<EquipmentStatus, string> = {
  OPERATIVE: 'Operativa',
  MAINTENANCE: 'En mantenimiento',
  OUT_OF_SERVICE: 'Fuera de servicio',
};

export const EQUIPMENT_STATUS_TONES: Record<EquipmentStatus, 'success' | 'warning' | 'danger'> = {
  OPERATIVE: 'success',
  MAINTENANCE: 'warning',
  OUT_OF_SERVICE: 'danger',
};
