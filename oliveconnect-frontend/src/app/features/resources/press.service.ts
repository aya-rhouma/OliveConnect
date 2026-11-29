import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Press } from '../../shared/models/lot2.models';

@Injectable({ providedIn: 'root' })
export class PressService {
  private readonly http = inject(HttpClient);
  list(status?: Press['status']): Observable<Press[]> {
    return this.http.get<Press[]>('/api/presses', { params: status ? { status } : {} });
  }
}
