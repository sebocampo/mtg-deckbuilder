import { Component, input, output } from '@angular/core';

@Component({
  selector: 'app-modal-shell',
  standalone: true,
  templateUrl: './modal-shell.html',
  styleUrl: './modal-shell.scss',
  host: { '(document:keydown.escape)': 'dismissed.emit()' },
})
export class ModalShell {
  readonly width = input('400px');
  readonly dismissed = output<void>();
}