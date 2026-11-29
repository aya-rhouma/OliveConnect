import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { CurrentUser, LoginResponse, Role } from './auth.models';

interface Session {
  token: string;
  expiresAt: number;
  user: CurrentUser;
}

const STORAGE_KEY = 'oliveconnect.session';

/**
 * Session JWT (connexion du lot 1, T21) : POST /api/auth/login renvoie le jeton, gardé dans
 * sessionStorage (effacé à la fermeture du navigateur) et ajouté aux requêtes par authInterceptor.
 * Base commune de la coquille (T40) et de l'écran de connexion (T43).
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = signal<Session | null>(AuthService.restore());

  readonly user = computed(() => this.session()?.user ?? null);
  readonly isLoggedIn = computed(() => this.session() !== null);

  get token(): string | null {
    const s = this.session();
    if (s && s.expiresAt <= Date.now()) {
      this.clear(); // jeton expiré : on ne l'envoie plus
      return null;
    }
    return s?.token ?? null;
  }

  login(email: string, password: string): Observable<LoginResponse> {
    return this.http.post<LoginResponse>('/api/auth/login', { email: email.trim(), password }).pipe(
      tap(r => {
        const s: Session = { token: r.token, expiresAt: Date.now() + r.expiresInMs, user: r.user };
        sessionStorage.setItem(STORAGE_KEY, JSON.stringify(s));
        this.session.set(s);
      }),
    );
  }

  /** Déconnexion, puis retour à l'écran de connexion (avec la page à rouvrir si fournie). */
  logout(returnUrl?: string): void {
    this.clear();
    void this.router.navigate(['/connexion'], returnUrl ? { queryParams: { retour: returnUrl } } : {});
  }

  hasRole(...roles: Role[]): boolean {
    const role = this.user()?.role;
    return role !== undefined && roles.includes(role);
  }

  /** Page d'accueil selon le rôle, après connexion. */
  homeUrl(): string {
    switch (this.user()?.role) {
      case 'FARMER': return '/collectes/mes-demandes';
      case 'COLLECTION_MANAGER': return '/collectes/demandes';
      case 'TEAM_LEADER': return '/collectes/chef-equipe';
      case 'LOGISTICS_MANAGER': return '/collectes/ressources';
      default: return '/collectes/demandes';
    }
  }

  private clear(): void {
    sessionStorage.removeItem(STORAGE_KEY);
    this.session.set(null);
  }

  private static restore(): Session | null {
    try {
      const raw = sessionStorage.getItem(STORAGE_KEY);
      if (!raw) return null;
      const s = JSON.parse(raw) as Session;
      return s.expiresAt > Date.now() ? s : null;
    } catch {
      return null;
    }
  }
}
