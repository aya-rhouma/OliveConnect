import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Account, AccountCreate, AccountUpdate } from './account.models';

/** API d'administration des comptes (T56) : /api/users, réservée à l'administrateur. */
@Injectable({ providedIn: 'root' })
export class AccountService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/users';

  list(): Observable<Account[]> {
    return this.http.get<Account[]>(this.base);
  }

  create(body: AccountCreate): Observable<Account> {
    return this.http.post<Account>(this.base, body);
  }

  update(ref: string, body: AccountUpdate): Observable<Account> {
    return this.http.patch<Account>(`${this.base}/${ref}`, body);
  }
}
