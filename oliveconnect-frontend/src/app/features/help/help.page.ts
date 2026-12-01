import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ROLE_LABELS } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';

interface HelpTopic {
  title: string;
  path: string;
  summary: string;
  steps: string[];
  route: string;
}

const TOPICS: HelpTopic[] = [
  { title: 'Accueil et navigation', path: '/accueil', summary: 'Retrouvez les outils de votre espace et les rubriques accessibles selon votre rôle.', steps: ['Utilisez les cartes d’accès rapide pour ouvrir une fonctionnalité.', 'Le menu supérieur reste disponible lorsque vous changez de page.', 'Votre rôle détermine les rubriques affichées.'], route: '/accueil' },
  { title: 'Tableau de bord', path: '/tableau-de-bord', summary: 'Consultez les indicateurs qui résument l’activité de la filière.', steps: ['Parcourez les indicateurs pour suivre les volumes et l’activité.', 'Utilisez les filtres disponibles pour préciser la période.', 'Les données affichées dépendent des informations enregistrées dans la plateforme.'], route: '/tableau-de-bord' },
  { title: 'Vergers et carte', path: '/vergers', summary: 'Consultez les exploitations et localisez les vergers sur la carte.', steps: ['Ouvrez la carte pour explorer les positions disponibles.', 'Sélectionnez un verger pour afficher sa fiche et ses informations.', 'Les données accessibles dépendent de votre rôle et de votre périmètre.'], route: '/carte' },
  { title: 'Demandes de récolte', path: '/collectes/demandes', summary: 'Suivez le traitement des demandes et préparez les opérations de collecte.', steps: ['Consultez la liste des demandes et leurs statuts.', 'Ouvrez une demande pour voir les informations associées.', 'Les agriculteurs retrouvent leurs propres demandes dans « Mon espace ».'], route: '/collectes/demandes' },
  { title: 'Espace agriculteur', path: '/collectes/mes-demandes', summary: 'Créez et consultez vos demandes de récolte.', steps: ['Consultez vos demandes et leur statut.', 'Créez une demande en renseignant les informations demandées.', 'Ouvrez une demande pour suivre son traitement.'], route: '/collectes/mes-demandes' },
  { title: 'Tournées et équipes', path: '/collectes/tournees', summary: 'Organisez les tournées ou retrouvez le programme attribué à votre équipe.', steps: ['Les responsables consultent et organisent les tournées.', 'Les chefs d’équipe retrouvent leurs tournées dans « Vue équipe ».', 'Vérifiez les dates, les affectations et les statuts avant une collecte.'], route: '/collectes/tournees' },
  { title: 'Vue équipe', path: '/collectes/chef-equipe', summary: 'Retrouvez les tournées attribuées à votre équipe.', steps: ['Consultez les tournées qui vous sont affectées.', 'Vérifiez les informations de collecte et les dates.', 'Signalez les changements depuis les fonctions disponibles dans la tournée.'], route: '/collectes/chef-equipe' },
  { title: 'Ressources et pressoirs', path: '/collectes/ressources', summary: 'Suivez les ressources disponibles, les approvisionnements et les capacités.', steps: ['Consultez les onglets de ressources et d’approvisionnement.', 'Vérifiez les disponibilités avant de planifier une opération.', 'La capacité des pressoirs est accessible aux rôles autorisés.'], route: '/collectes/ressources' },
  { title: 'Pesées et capacité', path: '/pesees', summary: 'Consultez les informations de pesée et les capacités de traitement disponibles.', steps: ['Ouvrez la page Pesées pour parcourir les données enregistrées.', 'Choisissez les filtres ou la période proposés à l’écran.', 'La capacité des pressoirs figure dans la rubrique dédiée aux rôles autorisés.'], route: '/pesees' },
  { title: 'Alertes et pesées', path: '/alertes', summary: 'Retrouvez les alertes de suivi et les données de pesée de votre espace.', steps: ['Consultez les alertes pour repérer les éléments à traiter.', 'Ouvrez une alerte pour lire son contexte et son état.', 'Les pesées sont disponibles depuis le menu principal.'], route: '/alertes' },
  { title: 'Comptes et référentiels', path: '/admin/comptes', summary: 'Les administrateurs et responsables autorisés gèrent les accès et les données de référence.', steps: ['Les comptes peuvent être créés, consultés ou désactivés.', 'Attribuez à chaque compte le rôle correspondant à sa mission.', 'Les référentiels centralisent les données partagées de la plateforme.'], route: '/admin/comptes' },
];

@Component({
  selector: 'app-help-page',
  imports: [RouterLink],
  templateUrl: './help.page.html',
  styleUrl: './help.page.css',
})
export class HelpPage {
  private readonly route = inject(ActivatedRoute);
  private readonly auth = inject(AuthService);
  private readonly queryParams = toSignal(this.route.queryParamMap);
  protected readonly topics = TOPICS;
  protected readonly roleLabel = computed(() => {
    const role = this.auth.user()?.role;
    return role ? ROLE_LABELS[role] : '';
  });
  protected readonly pagePath = computed(() => this.queryParams()?.get('page')?.split('?')[0] ?? '/accueil');
  protected readonly currentTopic = computed(() => {
    const path = this.pagePath();
    return TOPICS.find(topic => path === topic.route || (topic.path !== '/accueil' && path.startsWith(topic.path))) ?? TOPICS[0];
  });
}
