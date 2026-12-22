import {HttpClient} from '@angular/common/http';
import {inject, Inject, Injectable} from '@angular/core';
import {Observable} from 'rxjs';
import {Paciente, PacienteRequest} from '../core/api';

/** Conversa com o PacienteController */
@Injectable({providedIn: "root"})
export class PacienteService{
  private readonly hhtp = inject(HttpClient);

  /** GET/ api/pacientes:  os pacientes que eu acompanho. */
  listar(): Observable<Paciente[]>{
    return this.hhtp.get<Paciente[]>('/api/pacientes');
  }

  /** POST /api/pacientes: cadastra um paciente (eu viro o responsável) */
  criar(dados: PacienteRequest): Observable<Paciente> {
    return this.hhtp.post<Paciente>('/api/pacientes',dados);
  }
}

