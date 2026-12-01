import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ROLE_LABELS, Role } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { apiErrorMessage } from '../../core/http/api-error';
import { RegistrationService } from './registration.service';

@Component({
  selector: 'app-registration-page',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './registration.page.html',
  styleUrl: './registration.page.css',
})
export class RegistrationPage {
  private readonly api = inject(RegistrationService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly roles: Role[] = ['FARMER', 'COLLECTION_MANAGER', 'TEAM_LEADER', 'LOGISTICS_MANAGER'];
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = this.fb.group({
    fullName: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    role: ['FARMER' as Role, Validators.required],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    confirmPassword: ['', Validators.required],
    phone: [''],
    governorate: [''],
    delegation: [''],
  });

  constructor() { this.setFarmerValidators(true); }

  protected onRoleChanged(role: Role): void {
    this.setFarmerValidators(role === 'FARMER');
  }

  protected submit(): void {
    this.error.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    if (value.password !== value.confirmPassword) {
      this.form.controls.confirmPassword.setErrors({ mismatch: true });
      this.form.controls.confirmPassword.markAsTouched();
      return;
    }
    this.saving.set(true);
    this.api.register({
      fullName: value.fullName.trim(), email: value.email.trim(), password: value.password, role: value.role,
      phone: value.phone.trim(), governorate: value.governorate.trim(), delegation: value.delegation.trim(),
    }).subscribe({
      next: response => {
        this.saving.set(false);
        this.auth.completeLogin(response);
        void this.router.navigateByUrl(this.auth.homeUrl());
      },
      error: e => { this.saving.set(false); this.error.set(apiErrorMessage(e)); },
    });
  }

  private setFarmerValidators(required: boolean): void {
    this.form.controls.phone.setValidators(required ? [Validators.required, Validators.maxLength(40)] : []);
    this.form.controls.governorate.setValidators(required ? [Validators.required, Validators.maxLength(100)] : []);
    this.form.controls.delegation.setValidators(required ? [Validators.required, Validators.maxLength(100)] : []);
    this.form.controls.phone.updateValueAndValidity();
    this.form.controls.governorate.updateValueAndValidity();
    this.form.controls.delegation.updateValueAndValidity();
  }
}
