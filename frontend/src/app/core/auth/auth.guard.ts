import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { TokenStore } from './token.store';

/** Telas de quem já entrou: sem token, vai para "Entrar". */
export const logadoGuard: CanActivateFn = () =>
  inject(TokenStore).logado() || inject(Router).parseUrl('/entrar');

/** Telas de Entrar e Criar conta: quem já entrou vai direto para "Hoje". */
export const visitanteGuard: CanActivateFn = () =>
  !inject(TokenStore).logado() || inject(Router).parseUrl('/hoje');
