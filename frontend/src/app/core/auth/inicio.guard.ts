import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { PacienteService } from '../../paciente/paciente.service';

/**
 * A tela inicial ("/"): quem só usa o app para os próprios remédios, convidado pela família
 * (o próprio paciente), vai direto para o modo tela grande. Os outros vão para o Hoje.
 * A notificação do celular abre sempre "/", e esta guarda decide.
 */
export const inicioGuard: CanActivateFn = () => {
  const router = inject(Router);
  return inject(PacienteService)
    .listar()
    .pipe(
      map((lista) =>
        lista.length > 0 && lista.every((p) => p.meuPapel === 'PROPRIO_PACIENTE')
          ? router.parseUrl('/tela-grande')
          : router.parseUrl('/hoje'),
      ),
      catchError(() => of(router.parseUrl('/hoje'))),
    );
};
