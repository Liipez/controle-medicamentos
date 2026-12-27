import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { AvisosService } from '../core/avisos.service';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { remedio } from '../../testes/exemplos';
import { RemediosComponent } from './remedios.component';

describe('RemediosComponent', () => {
  let http: HttpTestingController;

  function abrir(remedios: unknown[]) {
    TestBed.configureTestingModule({
      imports: [RemediosComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(RemediosComponent);
    fixture.componentRef.setInput('pacienteId', 'p1');
    fixture.detectChanges();
    http.expectOne('/api/pacientes/p1/medicamentos?incluirInativos=true').flush(remedios);
    fixture.detectChanges();
    return fixture;
  }

  it('mostra o estoque de cada remédio e leva ao detalhe dele', () => {
    const fixture = abrir([remedio({ estoque: 8, diasRestantes: 4 })]);
    const tela: HTMLElement = fixture.nativeElement;

    expect(tela.textContent).toContain('Losartana 50mg');
    expect(tela.textContent).toContain('8 comprimidos · dá 4 dias');
    expect(tela.querySelector('a.card-link')?.getAttribute('href')).toBe('/medicamentos/m1');
  });

  it('mostra o selo Acabando só no remédio com estoque baixo', () => {
    const fixture = abrir([remedio({ id: 'm1', estoqueBaixo: true }), remedio({ id: 'm2', estoqueBaixo: false })]);

    expect(fixture.nativeElement.querySelectorAll('.selo').length).toBe(1);
  });

  it('avisa quando o paciente ainda não tem remédio', () => {
    const fixture = abrir([]);

    expect(fixture.nativeElement.textContent).toContain('Nenhum remédio cadastrado ainda.');
  });

  it('cadastrar manda o remédio (vazio vira null) e busca a lista de novo', () => {
    const fixture = abrir([]);
    const tela = fixture.componentInstance;
    tela.mostrandoFormulario.set(true);

    tela.form.setValue({ nome: ' Losartana ', unidade: 'COMPRIMIDO', concentracao: '50mg', estoqueInicial: 30, instrucoes: '' });
    tela.cadastrar();

    const req = http.expectOne({ method: 'POST', url: '/api/pacientes/p1/medicamentos' });
    expect(req.request.body).toEqual({
      nome: 'Losartana', unidade: 'COMPRIMIDO', concentracao: '50mg', estoqueInicial: 30, instrucoes: null,
    });
    req.flush(remedio());
    http.expectOne({ method: 'GET', url: '/api/pacientes/p1/medicamentos?incluirInativos=true' }).flush([remedio()]);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Losartana 50mg');
    expect(tela.mostrandoFormulario()).toBe(false);
  });

  it('comprei mais soma no estoque e busca a lista de novo', () => {
    const fixture = abrir([remedio({ estoque: 8 })]);
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({ afterClosed: () => of(30) } as never);

    fixture.componentInstance.comprei(fixture.componentInstance.remedios()![0]);

    const req = http.expectOne('/api/medicamentos/m1/estoque/entradas');
    expect(req.request.body).toEqual({ quantidade: 30 });
    req.flush({});
    http.expectOne('/api/pacientes/p1/medicamentos?incluirInativos=true').flush([remedio({ estoque: 38 })]);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('38 comprimidos');
  });

  it('comprei mais não chama a API quando a pessoa cancela', () => {
    const fixture = abrir([remedio()]);
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({ afterClosed: () => of(undefined) } as never);

    fixture.componentInstance.comprei(fixture.componentInstance.remedios()![0]);

    http.expectNone('/api/medicamentos/m1/estoque/entradas');
  });

  // ---- remédios parados ----

  it('o link dos parados só aparece quando há parados, com a contagem', () => {
    const sem = abrir([remedio()]);
    expect(sem.nativeElement.textContent).not.toContain('Ver remédios parados');
    TestBed.resetTestingModule();

    const com = abrir([remedio(), remedio({ id: 'm8', nome: 'Dipirona', ativo: false }), remedio({ id: 'm9', nome: 'Omeprazol', ativo: false })]);
    expect(com.nativeElement.textContent).toContain('Ver remédios parados (2)');
    // Os parados não entram na lista principal
    expect(com.nativeElement.querySelectorAll('mat-card.remedio').length).toBe(1);
  });

  it('Voltar a tomar reativa e leva para a página do remédio, pedindo a receita', () => {
    const fixture = abrir([remedio(), remedio({ id: 'm9', nome: 'Omeprazol', ativo: false })]);
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const sucesso = vi.spyOn(TestBed.inject(AvisosService), 'sucesso');

    fixture.componentInstance.mostrandoParados.set(true);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Omeprazol');
    const botao = Array.from(fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>).find((b) =>
      b.textContent?.includes('Voltar a tomar'),
    )!;
    botao.click();

    http.expectOne({ method: 'POST', url: '/api/medicamentos/m9/reativar' }).flush(remedio({ id: 'm9', ativo: true }));
    expect(navegar).toHaveBeenCalledWith(['/medicamentos', 'm9']);
    expect(sucesso).toHaveBeenCalledWith('Cadastre a receita de novo.');
  });
});
