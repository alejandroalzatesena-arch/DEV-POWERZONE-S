export interface Gym {
  id: number;
  name: string;
  slug: string;
  legalName?: string | null;
  email?: string | null;
  phone?: string | null;
  address?: string | null;
  city?: string | null;
  country?: string | null;
  timezone: string;
  logoUrl?: string | null;
  primaryColor?: string | null;
  accentColor?: string | null;
  openingTime?: string | null;
  closingTime?: string | null;
  maxCapacity?: number | null;
  active: boolean;
}

export interface GymRequest extends Omit<Gym, 'id' | 'active'> {
  active?: boolean;
}

export interface GymConfigRequest {
  name: string;
  legalName?: string | null;
  email?: string | null;
  phone?: string | null;
  address?: string | null;
  city?: string | null;
  country?: string | null;
  timezone: string;
  logoUrl?: string | null;
  primaryColor?: string | null;
  accentColor?: string | null;
  openingTime?: string | null;
  closingTime?: string | null;
  maxCapacity?: number | null;
}
