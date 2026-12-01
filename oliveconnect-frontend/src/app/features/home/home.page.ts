import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ROLE_LABELS, Role } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';

interface HomeAction {
  title: string;
  description: string;
  path: string;
  roles: Role[];
}

const ACTIONS: HomeAction[] = [
  { title: 'Tableau de bord', description: 'Consultez les indicateurs de suivi et l’activité.', path: '/tableau-de-bord', roles: ['ADMIN', 'COLLECTION_MANAGER', 'LOGISTICS_MANAGER'] },
  { title: 'Demandes de récolte', description: 'Suivez les demandes et leur traitement.', path: '/collectes/demandes', roles: ['ADMIN', 'COLLECTION_MANAGER'] },
  { title: 'Mes demandes', description: 'Créez et consultez vos demandes de récolte.', path: '/collectes/mes-demandes', roles: ['FARMER'] },
  { title: 'Tournées', description: 'Organisez les collectes et consultez les tournées.', path: '/collectes/tournees', roles: ['ADMIN', 'COLLECTION_MANAGER'] },
  { title: 'Mes tournées', description: 'Retrouvez les tournées affectées à votre équipe.', path: '/collectes/chef-equipe', roles: ['ADMIN', 'TEAM_LEADER'] },
  { title: 'Carte des vergers', description: 'Explorez les vergers et leurs positions.', path: '/carte', roles: ['ADMIN', 'FARMER', 'COLLECTION_MANAGER', 'TEAM_LEADER'] },
  { title: 'Ressources', description: 'Gérez les ressources et les approvisionnements.', path: '/collectes/ressources', roles: ['ADMIN', 'LOGISTICS_MANAGER'] },
  { title: 'Pesées', description: 'Consultez les informations de pesée.', path: '/pesees', roles: ['ADMIN', 'FARMER', 'COLLECTION_MANAGER', 'TEAM_LEADER', 'LOGISTICS_MANAGER', 'PRESS_MANAGER'] },
  { title: 'Alertes', description: 'Consultez les alertes et leur état.', path: '/alertes', roles: ['ADMIN', 'FARMER', 'COLLECTION_MANAGER', 'TEAM_LEADER'] },
  { title: 'Capacité des pressoirs', description: 'Consultez les capacités de traitement.', path: '/pressoirs/capacite', roles: ['ADMIN', 'PRESS_MANAGER'] },
  { title: 'Comptes utilisateurs', description: 'Administrez les accès et les rôles.', path: '/admin/comptes', roles: ['ADMIN'] },
];

@Component({
  selector: 'app-home-page',
  imports: [RouterLink],
  templateUrl: './home.page.html',
  styleUrl: './home.page.css',
})
export class HomePage {
  protected readonly auth = inject(AuthService);
  protected readonly roleLabel = computed(() => {
    const role = this.auth.user()?.role;
    return role ? ROLE_LABELS[role] : '';
  });
  protected readonly actions = computed(() => {
    const role = this.auth.user()?.role;
    return role ? ACTIONS.filter(action => action.roles.includes(role)) : [];
  });
}
