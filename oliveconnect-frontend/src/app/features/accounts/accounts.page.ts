import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ROLE_LABELS, Role } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { apiErrorMessage } from '../../core/http/api-error';
import { FarmerOption } from '../orchards/orchard.models';
import { OrchardService } from '../orchards/orchard.service';
import { Account, ALL_ROLES } from './account.models';
import { AccountService } from './account.service';

/** Administration des comptes (T56) : liste, création, modification, activation et désactivation. */
@Component({
  selector: 'app-accounts-page',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './accounts.page.html',
  styleUrl: './accounts.page.css',
})
export class AccountsPage implements OnInit {
  private readonly api = inject(AccountService);
  private readonly farmerApi = inject(OrchardService);
  private readonly auth = inject(AuthService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly roleLabels = ROLE_LABELS;
  protected readonly roles = ALL_ROLES;

  protected readonly accounts = signal<Account[]>([]);
  protected readonly farmers = signal<FarmerOption[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly search = signal('');
  /** null = formulaire fermé, 'new' = création, sinon code du compte modifié. */
  protected readonly editing = signal<string | null>(null);
  protected readonly farmerRole = signal(false);
  protected readonly myId = computed(() => this.auth.user()?.id ?? '');

  protected readonly visible = computed(() => {
    const q = this.search().trim().toLowerCase();
    return this.accounts().filter(a =>
      !q || [a.code, a.email, a.fullName, ROLE_LABELS[a.role]].some(v => v.toLowerCase().includes(q)));
  });

  protected readonly form = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    fullName: ['', Validators.required],
    role: ['FARMER' as Role, Validators.required],
    farmerId: [''],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    enabled: [true],
  });

  ngOnInit(): void {
    this.load();
    this.farmerApi.farmers().subscribe({
      next: f => this.farmers.set(f),
      error: () => { /* le code de l'agriculteur reste affiché si la liste ne charge pas */ },
    });
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.list().subscribe({
      next: list => {
        this.accounts.set(list);
        this.loading.set(false);
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.loading.set(false);
      },
    });
  }

  protected farmerLabel(id: string | null): string {
    if (!id) return '—';
    return this.farmers().find(f => f.id === id)?.label ?? id;
  }

  protected startNew(): void {
    this.form.reset({ email: '', fullName: '', role: 'FARMER', farmerId: '', password: '', enabled: true });
    this.form.controls.email.enable();
    this.setPasswordRules(true);
    this.farmerRole.set(true);
    this.open('new');
  }

  protected startEdit(a: Account): void {
    this.form.reset({ email: a.email, fullName: a.fullName, role: a.role, farmerId: a.farmerId ?? '', password: '', enabled: a.enabled });
    this.form.controls.email.disable(); // l'adresse e-mail identifie le compte : elle ne change pas
    this.setPasswordRules(false);
    this.farmerRole.set(a.role === 'FARMER');
    this.open(a.code);
  }

  protected cancelForm(): void {
    this.editing.set(null);
    this.formError.set(null);
  }

  protected onRoleChosen(role: string): void {
    this.farmerRole.set(role === 'FARMER');
  }

  protected save(): void {
    this.formError.set(null);
    const v = this.form.getRawValue();
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.formError.set('Formulaire incomplet : vérifiez les champs en rouge.');
      return;
    }
    const isFarmer = v.role === 'FARMER';
    if (isFarmer && !v.farmerId) {
      this.formError.set("Un compte agriculteur doit être associé à un agriculteur.");
      return;
    }
    const target = this.editing();
    this.saving.set(true);
    const call = target === 'new'
      ? this.api.create({
          email: v.email.trim(), password: v.password, fullName: v.fullName.trim(),
          role: v.role, farmerId: isFarmer ? v.farmerId : undefined,
        })
      : this.api.update(target as string, {
          fullName: v.fullName.trim(), role: v.role, enabled: v.enabled,
          farmerId: isFarmer ? v.farmerId : undefined, password: v.password || undefined,
        });
    call.subscribe({
      next: saved => {
        this.saving.set(false);
        this.editing.set(null);
        this.notice.set(target === 'new' ? `Compte ${saved.code} créé.` : `Compte ${saved.code} mis à jour.`);
        this.load();
      },
      error: e => {
        this.saving.set(false);
        this.formError.set(apiErrorMessage(e));
      },
    });
  }

  protected toggleEnabled(a: Account): void {
    const action = a.enabled ? 'désactiver' : 'réactiver';
    if (!confirm(`Voulez-vous ${action} le compte de ${a.fullName} (${a.email}) ?`)) return;
    this.error.set(null);
    this.notice.set(null);
    this.api.update(a.code, { enabled: !a.enabled }).subscribe({
      next: saved => {
        this.notice.set(`Compte ${saved.code} ${saved.enabled ? 'réactivé' : 'désactivé'}.`);
        this.load();
      },
      error: e => this.error.set(apiErrorMessage(e)),
    });
  }

  private setPasswordRules(required: boolean): void {
    const rules = [Validators.minLength(8), Validators.maxLength(72)];
    this.form.controls.password.setValidators(required ? [Validators.required, ...rules] : rules);
    this.form.controls.password.updateValueAndValidity();
  }

  private open(target: string): void {
    this.notice.set(null);
    this.formError.set(null);
    this.editing.set(target);
  }
}
