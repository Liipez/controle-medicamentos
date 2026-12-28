import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Estoque, Medicamento, MedicamentoEdicao, MedicamentoRequest, Posologia, PosologiaRequest } from '../core/api';

/** Conversa com o MedicamentoController, o EstoqueController e o PosologiaController. */
@Injectable({ providedIn: 'root' })
export class MedicamentoService {
  private readonly http = inject(HttpClient);

  /** Os remédios do paciente (só os ativos, a não ser que peça os inativos). */
  listar(pacienteId: string, incluirInativos = false): Observable<Medicamento[]> {
    const params = incluirInativos ? new HttpParams().set('incluirInativos', 'true') : undefined;
    return this.http.get<Medicamento[]>(`/api/pacientes/${pacienteId}/medicamentos`, { params });
  }

  criar(pacienteId: string, dados: MedicamentoRequest): Observable<Medicamento> {
    return this.http.post<Medicamento>(`/api/pacientes/${pacienteId}/medicamentos`, dados);
  }

  buscar(id: string): Observable<Medicamento> {
    return this.http.get<Medicamento>(`/api/medicamentos/${id}`);
  }

  /** Corrige os dados do remédio (o estoque não muda). */
  editar(id: string, dados: MedicamentoEdicao): Observable<Medicamento> {
    return this.http.put<Medicamento>(`/api/medicamentos/${id}`, dados);
  }

  /** Voltou a tomar um remédio parado (a receita é cadastrada de novo). */
  reativar(id: string): Observable<Medicamento> {
    return this.http.post<Medicamento>(`/api/medicamentos/${id}/reativar`, {});
  }

  /** Com quantos dias de antecedência avisar que está acabando (1 a 60). */
  aviso(id: string, dias: number): Observable<Estoque> {
    return this.http.put<Estoque>(`/api/medicamentos/${id}/estoque/aviso`, { diasParaAviso: dias });
  }

  /** Parou de tomar: encerra as receitas e apaga as doses futuras (o histórico fica). */
  desativar(id: string): Observable<Medicamento> {
    return this.http.post<Medicamento>(`/api/medicamentos/${id}/desativar`, {});
  }

  estoque(id: string): Observable<Estoque> {
    return this.http.get<Estoque>(`/api/medicamentos/${id}/estoque`);
  }

  /** "Comprei mais": soma no estoque. */
  comprei(id: string, quantidade: number): Observable<Estoque> {
    return this.http.post<Estoque>(`/api/medicamentos/${id}/estoque/entradas`, { quantidade });
  }

  /** Corrige o saldo: positivo soma, negativo subtrai. O motivo fica no histórico. */
  ajustar(id: string, quantidade: number, motivo: string): Observable<Estoque> {
    return this.http.post<Estoque>(`/api/medicamentos/${id}/estoque/ajustes`, { quantidade, motivo });
  }

  receitas(id: string): Observable<Posologia[]> {
    return this.http.get<Posologia[]>(`/api/medicamentos/${id}/posologias`);
  }

  criarReceita(id: string, dados: PosologiaRequest): Observable<Posologia> {
    return this.http.post<Posologia>(`/api/medicamentos/${id}/posologias`, dados);
  }

  /** Troca a receita: a antiga é encerrada hoje e a nova vale daqui para a frente. */
  editarReceita(posologiaId: string, dados: PosologiaRequest): Observable<Posologia> {
    return this.http.put<Posologia>(`/api/posologias/${posologiaId}`, dados);
  }

  encerrarReceita(posologiaId: string): Observable<Posologia> {
    return this.http.post<Posologia>(`/api/posologias/${posologiaId}/encerrar`, {});
  }
}
