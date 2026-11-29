/** Couleurs des graphiques, dans la charte OliveConnect (olive, vert tendre, or, brun). */
export const CHART_COLORS = ['#4b5d23', '#8a9a3b', '#c9a227', '#7a5c3a', '#6b8e5a', '#a3b18a'];

export function chartColor(index: number): string {
  return CHART_COLORS[index % CHART_COLORS.length];
}
