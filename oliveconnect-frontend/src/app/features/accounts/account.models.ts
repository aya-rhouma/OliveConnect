import { Role } from '../../core/auth/auth.models';

/** Modèles de l'administration des comptes (T56), calqués sur UserDto, UserCreateDto et UserUpdateDto. */
export interface Account {
  id: string;
  code: string;
  email: string;
  fullName: string;
  role: Role;
  farmerId: string | null;
  enabled: boolean;
  dataOrigin: string;
  createdAt: string;
  updatedAt: string;
}

export interface AccountCreate {
  email: string;
  password: string;
  fullName: string;
  role: Role;
  farmerId?: string;
}

/** Tous les champs sont facultatifs : seuls ceux envoyés sont modifiés. */
export interface AccountUpdate {
  fullName?: string;
  role?: Role;
  farmerId?: string;
  enabled?: boolean;
  password?: string;
}

export const ALL_ROLES: Role[] = ['ADMIN', 'FARMER', 'COLLECTION_MANAGER', 'TEAM_LEADER', 'LOGISTICS_MANAGER', 'PRESS_MANAGER'];
