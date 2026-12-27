import { AbstractControl, ValidationErrors } from '@angular/forms';

/** Recusa um texto só com espaços (o back-end também recusa, com @NotBlank). */
export function naoEmBranco(c: AbstractControl): ValidationErrors | null {
  return typeof c.value === 'string' && c.value.length > 0 && c.value.trim() === '' ? { emBranco: true } : null;
}
