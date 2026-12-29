import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Calendario, Painel } from '../core/api';

/** Conversa com o PainelController e o RelatorioController. */
@Injectable({ providedIn: 'root' })
export class PainelService {
  private readonly http = inject(HttpClient);

  /** A adesão dos últimos N dias (7 ou 30). */
  painel(pacienteId: string, dias: number): Observable<Painel> {
    return this.http.get<Painel>(`/api/pacientes/${pacienteId}/painel`, {
      params: new HttpParams().set('dias', dias),
    });
  }

  /** O calendário de um mês ("2026-12"); sem mês, o mês atual. */
  calendario(pacienteId: string, mes?: string): Observable<Calendario> {
    const params = mes ? new HttpParams().set('mes', mes) : undefined;
    return this.http.get<Calendario>(`/api/pacientes/${pacienteId}/calendario`, { params });
  }

  /** O PDF dos últimos 30 dias, como arquivo (Blob). O token vai pelo interceptor. */
  relatorio(pacienteId: string): Observable<Blob> {
    return this.http.get(`/api/pacientes/${pacienteId}/relatorio`, { responseType: 'blob' });
  }
}
