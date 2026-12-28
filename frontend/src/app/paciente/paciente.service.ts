import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Paciente, PacienteRequest } from '../core/api';

/** Conversa com o PacienteController.java. */
@Injectable({ providedIn: 'root' })
export class PacienteService {
  private readonly http = inject(HttpClient);

  /** GET /api/pacientes: os pacientes que eu acompanho. */
  listar(): Observable<Paciente[]> {
    return this.http.get<Paciente[]>('/api/pacientes');
  }

  /** POST /api/pacientes: cadastra um paciente (eu viro o responsável). */
  criar(dados: PacienteRequest): Observable<Paciente> {
    return this.http.post<Paciente>('/api/pacientes', dados);
  }

  /** PUT /api/pacientes/{id}: corrige nome, nascimento e observações. */
  editar(id: string, dados: PacienteRequest): Observable<Paciente> {
    return this.http.put<Paciente>(`/api/pacientes/${id}`, dados);
  }

  /** DELETE /api/pacientes/{id}: apaga o paciente com tudo (só o responsável). */
  excluir(id: string): Observable<void> {
    return this.http.delete<void>(`/api/pacientes/${id}`);
  }

  /** GET /api/pacientes/{id}: um paciente só (para mostrar o nome na página dele). */
  buscar(id: string): Observable<Paciente> {
    return this.http.get<Paciente>(`/api/pacientes/${id}`);
  }
}
