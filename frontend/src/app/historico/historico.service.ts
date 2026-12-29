import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Historico } from '../core/api';

/** Conversa com o HistoricoController. */
@Injectable({ providedIn: 'root' })
export class HistoricoService {
  private readonly http = inject(HttpClient);

  /** 50 eventos por vez; com `antesDe`, os que vieram antes daquele evento. */
  listar(pacienteId: string, antesDe?: string): Observable<Historico> {
    const params = antesDe ? new HttpParams().set('antesDe', antesDe) : undefined;
    return this.http.get<Historico>(`/api/pacientes/${pacienteId}/historico`, { params });
  }
}
