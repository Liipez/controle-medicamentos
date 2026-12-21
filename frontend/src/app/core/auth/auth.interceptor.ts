import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { TokenStore } from './token.store';

/**
 * Passa por TODA chamada HTTP do app (parecido com um filtro do Spring):
 * 1. Em produção, coloca o endereço da API na frente de "/api/...".
 * 2. Coloca "Authorization: Bearer <token>" (o botão Authorize do Swagger, automático).
 * 3. Se a API responder 401 (token vencido), apaga o token e volta para "Entrar".
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const tokens = inject(TokenStore);
  const router = inject(Router);

  const ehApi = req.url.startsWith('/api');
  const ehLogin = req.url.startsWith('/api/auth/');
  const token = tokens.token();

  let pedido = ehApi ? req.clone({ url: environment.apiUrl + req.url }) : req;
  if (ehApi && token) {
    pedido = pedido.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
  }

  return next(pedido).pipe(
    catchError((erro: unknown) => {
      // No login, 401 é "senha errada": a própria tela mostra a mensagem.
      if (erro instanceof HttpErrorResponse && erro.status === 401 && !ehLogin) {
        tokens.apagar();
        router.navigateByUrl('/entrar');
      }
      return throwError(() => erro);
    }),
  );
};
