import { Component, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';

/** Écran provisoire des entrées du menu dont la page n'est pas encore écrite (data.titre). */
@Component({
  selector: 'app-coming-soon',
  template: `
    <section class="page">
      <h1>{{ titre }}</h1>
      <p class="intro">Cet écran n'est pas encore disponible.</p>
    </section>
  `,
})
export class ComingSoonPage {
  protected readonly titre = inject(ActivatedRoute).snapshot.data['titre'] ?? 'Page';
}
