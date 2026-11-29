import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { OrchardFeatureCollection } from './orchard-map.models';

@Injectable({ providedIn: 'root' })
export class OrchardMapService {
  private readonly http = inject(HttpClient);

  loadOrchards(): Observable<OrchardFeatureCollection> {
    return this.http.get<OrchardFeatureCollection>('/api/orchards/geojson');
  }
}
