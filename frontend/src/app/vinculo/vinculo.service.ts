import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Convite, ConviteRequest, Permissoes } from '../core/api';

/** Conversa com o VinculoController: quem cuida de cada paciente, e os convites. */
@Injectable({ providedIn: 'root' })
export class VinculoService {
  private readonly http = inject(HttpClient);

  /** Quem cuida do paciente (e os convites ainda sem resposta). */
  doPaciente(pacienteId: string): Observable<Convite[]> {
    return this.http.get<Convite[]>(`/api/pacientes/${pacienteId}/vinculos`);
  }

  /** Só o responsável convida. A pessoa precisa já ter conta no app. */
  convidar(pacienteId: string, dados: ConviteRequest): Observable<Convite> {
    return this.http.post<Convite>(`/api/pacientes/${pacienteId}/convites`, dados);
  }

  alterarPermissoes(vinculoId: string, permissoes: Permissoes): Observable<Convite> {
    return this.http.put<Convite>(`/api/vinculos/${vinculoId}/permissoes`, permissoes);
  }

  /** O responsável tira alguém, ou a própria pessoa sai do cuidado. */
  remover(vinculoId: string): Observable<void> {
    return this.http.delete<void>(`/api/vinculos/${vinculoId}`);
  }

  /** Os convites que EU recebi e ainda não respondi. */
  meusConvites(): Observable<Convite[]> {
    return this.http.get<Convite[]>('/api/convites');
  }

  aceitar(vinculoId: string): Observable<Convite> {
    return this.http.post<Convite>(`/api/convites/${vinculoId}/aceitar`, {});
  }

  recusar(vinculoId: string): Observable<void> {
    return this.http.post<void>(`/api/convites/${vinculoId}/recusar`, {});
  }
}
