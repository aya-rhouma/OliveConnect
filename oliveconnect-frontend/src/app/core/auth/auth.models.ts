/** Rôles du backend (enum Role du lot 1). */
export type Role = 'ADMIN' | 'FARMER' | 'COLLECTION_MANAGER' | 'TEAM_LEADER' | 'LOGISTICS_MANAGER' | 'PRESS_MANAGER';

/** Compte connecté (UserDto du lot 1). `farmerId` n'est renseigné que pour un agriculteur. */
export interface CurrentUser {
  id: string;
  code: string;
  email: string;
  fullName: string;
  role: Role;
  farmerId: string | null;
}

/** Réponse de POST /api/auth/login (JwtResponseDto du lot 1). */
export interface LoginResponse {
  token: string;
  tokenType: string;
  expiresInMs: number;
  user: CurrentUser;
}

export const ROLE_LABELS: Record<Role, string> = {
  ADMIN: 'Administrateur',
  FARMER: 'Agriculteur',
  COLLECTION_MANAGER: 'Responsable de collecte',
  TEAM_LEADER: "Chef d'équipe",
  LOGISTICS_MANAGER: 'Responsable logistique',
  PRESS_MANAGER: 'Responsable du pressoir',
};
