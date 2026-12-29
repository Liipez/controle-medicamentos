import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { ComprasPaciente } from '../core/api';

/** Conversa com o ComprasController e guarda quantos remédios faltam (o número no menu). */
@Injectable({ providedIn: 'root' })
export class ComprasService {
  private readonly http = inject(HttpClient);

  /** Quantos remédios estão na lista agora. */
  readonly quantos = signal(0);

  listar(): Observable<ComprasPaciente[]> {
    return this.http
      .get<ComprasPaciente[]>('/api/compras')
      .pipe(tap((lista) => this.quantos.set(lista.reduce((soma, p) => soma + p.itens.length, 0))));
  }
}
