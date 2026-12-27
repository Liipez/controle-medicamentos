import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Agenda, Convite, RegistroDose } from '../core/api';

/** Conversa com o DoseController.java (e a lista de convites, para o aviso da tela Hoje). */
@Injectable({ providedIn: 'root' })
export class DoseService {
  private readonly http = inject(HttpClient);

  /** Sem data: hoje, no fuso de cada paciente. Com data: "2026-12-21". */
  agenda(data?: string): Observable<Agenda[]> {
    const params = data ? new HttpParams().set('data', data) : undefined;
    return this.http.get<Agenda[]>('/api/agenda', { params });
  }

  /** As doses do dia de um paciente só (aba Hoje da página dele). */
  agendaDoPaciente(pacienteId: string, data?: string): Observable<Agenda> {
    const params = data ? new HttpParams().set('data', data) : undefined;
    return this.http.get<Agenda>(`/api/pacientes/${pacienteId}/agenda`, { params });
  }

  /** Sem tomadaEm: tomou agora. Com: "2026-12-21T07:40:00-03:00" (tomou mais cedo e registrou depois). */
  tomar(doseId: string, tomadaEm?: string): Observable<RegistroDose> {
    return this.http.post<RegistroDose>(`/api/doses/${doseId}/tomar`, tomadaEm ? { tomadaEm } : {});
  }

  /** Volta a dose para "a tomar" (e devolve o comprimido ao estoque, se tinha baixado). */
  desfazer(doseId: string): Observable<RegistroDose> {
    return this.http.post<RegistroDose>(`/api/doses/${doseId}/desfazer`, {});
  }

  pular(doseId: string, motivo: string): Observable<RegistroDose> {
    return this.http.post<RegistroDose>(`/api/doses/${doseId}/pular`, { motivo });
  }

  convitesPendentes(): Observable<Convite[]> {
    return this.http.get<Convite[]>('/api/convites');
  }
}
