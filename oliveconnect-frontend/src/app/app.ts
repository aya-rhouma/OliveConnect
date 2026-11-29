import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

/** Racine de l'application ; la coquille de l'intranet (menu, mise en page) viendra avec T40. */
@Component({
  imports: [RouterOutlet],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {}
