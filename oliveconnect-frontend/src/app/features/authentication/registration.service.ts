import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { LoginResponse, Role } from '../../core/auth/auth.models';

export interface RegistrationRequest {
  fullName: string;
  email: string;
  password: string;
  role: Role;
  phone?: string;
  governorate?: string;
  delegation?: string;
}

@Injectable({ providedIn: 'root' })
export class RegistrationService {
  private readonly http = inject(HttpClient);

  register(request: RegistrationRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>('/api/auth/register', request);
  }
}
