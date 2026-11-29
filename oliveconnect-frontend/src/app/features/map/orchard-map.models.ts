export interface OrchardProperties {
  id: string;
  code: string;
  name: string;
  farmerId: string;
  delegation: string;
  treeCount: number;
  totalAreaHa: number;
  maturityLevel: number | null;
  mainVariety: string | null;
}

export interface OrchardFeature {
  type: 'Feature';
  geometry: { type: 'Point'; coordinates: [number, number] };
  properties: OrchardProperties;
}

export interface OrchardFeatureCollection {
  type: 'FeatureCollection';
  features: OrchardFeature[];
}
