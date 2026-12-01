import { Component, inject, isDevMode, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { RouterLink } from '@angular/router';
import { ROLE_LABELS, Role } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { apiErrorMessage } from '../../core/http/api-error';

/** Comptes du jeu de démonstration (db/seed/users.json), proposés en mode développement uniquement. */
const DEMO_ACCOUNTS: { email: string; role: Role }[] = [
  { email: 'mohamed.trabelsi@oliveconnect.tn', role: 'FARMER' },
  { email: 'collecte@oliveconnect.tn', role: 'COLLECTION_MANAGER' },
  { email: 'chef.equipe@oliveconnect.tn', role: 'TEAM_LEADER' },
  { email: 'logistique@oliveconnect.tn', role: 'LOGISTICS_MANAGER' },
  { email: 'admin@oliveconnect.tn', role: 'ADMIN' },
];

/** Écran de connexion (base commune de T43) : email + mot de passe, puis page d'accueil du rôle. */
@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './login.page.html',
  styleUrl: './login.page.css',
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });
  protected readonly submitting = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly demoAccounts = isDevMode() ? DEMO_ACCOUNTS : [];
  protected readonly roleLabels = ROLE_LABELS;

  protected useDemo(email: string): void {
    this.form.setValue({ email, password: 'Olive@2026' });
  }

  protected submit(): void {
    if (this.form.invalid || this.submitting()) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.error.set(null);
    const { email, password } = this.form.getRawValue();
    this.auth.login(email, password).subscribe({
      next: () => {
        const back = this.route.snapshot.queryParamMap.get('retour');
        void this.router.navigateByUrl(back && back.startsWith('/') ? back : this.auth.homeUrl());
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.submitting.set(false);
      },
    });
  }
}
