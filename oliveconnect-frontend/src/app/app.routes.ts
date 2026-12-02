import { Routes } from '@angular/router';
import { authGuard, guestGuard, roleGuard } from './core/auth/auth.guards';

const comingSoon = () => import('./features/placeholder/coming-soon.page').then(m => m.ComingSoonPage);

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'OliveConnect — La filière oléicole, simplement',
    loadComponent: () => import('./features/landing/landing.page').then(m => m.LandingPage),
  },
  {
    path: 'connexion',
    title: 'Connexion — OliveConnect',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/authentication/login.page').then(m => m.LoginPage),
  },
  {
    path: 'inscription',
    title: 'Créer un compte — OliveConnect',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/authentication/registration.page').then(m => m.RegistrationPage),
  },

  // Intranet : tout ce qui est sous la coquille exige une connexion (T40).
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./core/layout/shell.layout').then(m => m.ShellLayout),
    children: [
      {
        path: 'accueil',
        title: 'Accueil — OliveConnect',
        loadComponent: () => import('./features/home/home.page').then(m => m.HomePage),
      },
      {
        path: 'aide',
        title: 'Aide — OliveConnect',
        loadComponent: () => import('./features/help/help.page').then(m => m.HelpPage),
      },
      {
        path: 'meteo',
        title: 'Météo — OliveConnect',
        canActivate: [roleGuard('ADMIN', 'FARMER', 'COLLECTION_MANAGER')],
        loadComponent: () => import('./features/weather/weather.page').then(m => m.WeatherPage),
      },
      {
        path: 'tableau-de-bord',
        title: 'Tableau de bord — OliveConnect',
        canActivate: [roleGuard('ADMIN', 'COLLECTION_MANAGER', 'LOGISTICS_MANAGER')],
        loadComponent: () => import('./features/dashboard/dashboard.page').then(m => m.DashboardPage),
      },
      {
        path: 'carte',
        title: 'Carte des vergers — OliveConnect',
        canActivate: [roleGuard('ADMIN', 'FARMER', 'COLLECTION_MANAGER', 'TEAM_LEADER')],
        loadComponent: () => import('./features/map/position-map.page').then(m => m.PositionMapPage),
      },
      {
        path: 'pesees',
        title: 'Pesées — OliveConnect',
        loadComponent: () => import('./features/weighings/weighings.page').then(m => m.WeighingsPage),
      },
      {
        path: 'pressoirs/capacite',
        title: 'Capacité des pressoirs — OliveConnect',
        canActivate: [roleGuard('ADMIN', 'PRESS_MANAGER')],
        loadComponent: () => import('./features/press-capacity/press-capacity.page').then(m => m.PressCapacityPage),
      },

      // Lot 2 : collectes et ressources (écrans T44 à T57 à venir)
      {
        path: 'collectes',
        children: [
          {
            path: 'mes-demandes',
            title: 'Mon espace — OliveConnect',
            canActivate: [roleGuard('FARMER')],
            loadComponent: () => import('./features/harvest-requests/my-requests.page').then(m => m.MyRequestsPage),
          },
          {
            path: 'demandes',
            title: 'Demandes de récolte — OliveConnect',
            canActivate: [roleGuard('ADMIN', 'COLLECTION_MANAGER')],
            loadComponent: () => import('./features/harvest-requests/requests-queue.page').then(m => m.RequestsQueuePage),
          },
          {
            path: 'tournees',
            title: 'Tournées — OliveConnect',
            canActivate: [roleGuard('ADMIN', 'COLLECTION_MANAGER')],
            loadComponent: () => import('./features/tours/tours.page').then(m => m.ToursPage),
          },
          {
            path: 'ressources',
            title: 'Ressources et approvisionnements — OliveConnect',
            canActivate: [roleGuard('ADMIN', 'LOGISTICS_MANAGER')],
            loadComponent: () => import('./features/resources/resources.page').then(m => m.ResourcesPage),
          },
          {
            path: 'chef-equipe',
            title: 'Mes tournées — OliveConnect',
            canActivate: [roleGuard('ADMIN', 'TEAM_LEADER')],
            loadComponent: () => import('./features/tours/team-leader.page').then(m => m.TeamLeaderPage),
          },
          {
            path: '**',
            title: 'Collectes — OliveConnect',
            loadComponent: () => import('./features/collectes/collectes-home.page').then(m => m.CollectesHomePage),
          },
        ],
      },

      // Lot 1 : écrans T47, T51, T54, T56 (provisoires jusqu'à leur écriture)
      {
        path: 'vergers',
        title: 'Vergers — OliveConnect',
        canActivate: [roleGuard('ADMIN', 'FARMER', 'COLLECTION_MANAGER', 'TEAM_LEADER')],
        loadComponent: () => import('./features/orchards/orchards.page').then(m => m.OrchardsPage),
      },
      {
        path: 'alertes',
        title: 'Alertes — OliveConnect',        
        canActivate: [roleGuard('ADMIN', 'FARMER', 'COLLECTION_MANAGER', 'TEAM_LEADER')],
        loadComponent: () => import('./features/alerts/alerts.page').then(m => m.AlertsPage),
      },
      {
        path: 'referentiels',
        title: 'Référentiels — OliveConnect',
        data: { titre: 'Référentiels et statistiques' },
        canActivate: [roleGuard('ADMIN', 'COLLECTION_MANAGER')],
                loadComponent: () => import('./features/reference/reference.page').then(m => m.ReferencePage),
      },
      {
        path: 'admin/comptes',
        title: 'Comptes — OliveConnect',
        data: { titre: 'Administration des comptes' },
        canActivate: [roleGuard('ADMIN')],
                loadComponent: () => import('./features/accounts/accounts.page').then(m => m.AccountsPage),
      },
            {
        path: 'demo-graphiques',
        title: 'Démonstration des graphiques — OliveConnect',
        canActivate: [roleGuard('ADMIN')],
        loadComponent: () => import('./features/demo-charts/charts-demo.page').then(m => m.ChartsDemoPage),
      },
    ],
  },

  { path: '**', redirectTo: 'connexion' },
];
