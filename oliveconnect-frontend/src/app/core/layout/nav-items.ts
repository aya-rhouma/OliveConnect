import { Role } from '../auth/auth.models';

export interface NavItem {
  label: string;
  path: string;
  /** Rôles qui voient l'entrée ; absent = tous les rôles connectés. */
  roles?: Role[];
}

/**
 * Menu de l'intranet, filtré par rôle dans la coquille (ShellLayout).
 * Les membres 2 et 3 ajoutent leurs entrées ici, dans la section de leur lot.
 * Le backend reste l'autorité sur les droits : ce menu évite seulement d'afficher des liens inutiles.
 */
export const NAV_ITEMS: NavItem[] = [
  { label: 'Dashboard', path: '/tableau-de-bord', roles: ['ADMIN', 'COLLECTION_MANAGER', 'LOGISTICS_MANAGER'] },
  { label: 'Météo', path: '/meteo', roles: ['ADMIN', 'FARMER', 'COLLECTION_MANAGER'] },
  // Lot 2 : collectes et ressources (chemins déjà utilisés par AuthService.homeUrl)
  { label: 'Mon espace', path: '/collectes/mes-demandes', roles: ['FARMER'] },
  { label: 'Demandes', path: '/collectes/demandes', roles: ['ADMIN', 'COLLECTION_MANAGER'] },
  { label: 'Tournées', path: '/collectes/tournees', roles: ['ADMIN', 'COLLECTION_MANAGER'] },
  { label: 'Mon espace', path: '/collectes/chef-equipe', roles: ['TEAM_LEADER'] },
  { label: 'Ressources', path: '/collectes/ressources', roles: ['ADMIN', 'LOGISTICS_MANAGER'] },

  // Lot 1 : exploitations, alertes, accès
  { label: 'Vergers', path: '/vergers', roles: ['ADMIN', 'FARMER', 'COLLECTION_MANAGER', 'TEAM_LEADER'] },
  { label: 'Alertes', path: '/alertes', roles: ['ADMIN', 'FARMER', 'COLLECTION_MANAGER', 'TEAM_LEADER'] },
  { label: 'Référentiels', path: '/referentiels', roles: ['ADMIN', 'COLLECTION_MANAGER'] },
  { label: 'Comptes', path: '/admin/comptes', roles: ['ADMIN'] },
  { label: 'Graphiques', path: '/demo-graphiques', roles: ['ADMIN'] },

  // Lot 3 : pressoirs, carte, tableau de bord
  { label: 'Capacité pressoirs', path: '/pressoirs/capacite', roles: ['ADMIN', 'PRESS_MANAGER'] },
  { label: 'Carte', path: '/carte' },
  { label: 'Pesées', path: '/pesees', roles: ['FARMER', 'TEAM_LEADER'] },
];
