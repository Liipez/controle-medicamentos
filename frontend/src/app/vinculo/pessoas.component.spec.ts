import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { AvisosService } from '../core/avisos.service';
import { vinculo } from '../../testes/exemplos';
import { PessoasComponent } from './pessoas.component';

const ANA = vinculo({ id: 'v2', usuarioId: 'u2', nome: 'Ana', email: 'ana@exemplo.com', papel: 'FAMILIAR', podeEditar: false });

describe('PessoasComponent', () => {
  let http: HttpTestingController;

  function abrir(meuId: string, pessoas: unknown[]) {
    TestBed.configureTestingModule({
      imports: [PessoasComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(PessoasComponent);
    fixture.componentRef.setInput('pacienteId', 'p1');
    fixture.detectChanges();
    http.expectOne('/api/usuarios/me').flush({ id: meuId, nome: 'x', email: 'x', fusoHorario: 'America/Sao_Paulo' });
    http.expectOne('/api/pacientes/p1/vinculos').flush(pessoas);
    fixture.detectChanges();
    return fixture;
  }

  it('o responsável vê as permissões e o botão de convidar', () => {
    const fixture = abrir('u1', [vinculo(), ANA]);
    const texto = fixture.nativeElement.textContent;

    expect(texto).toContain('Felipe (você)');
    expect(texto).toContain('Familiar');
    expect(fixture.nativeElement.querySelectorAll('mat-slide-toggle').length).toBe(3);
    expect(texto).toContain('Convidar alguém');
  });

  it('quem não é responsável não convida nem mexe em permissões, mas pode sair', () => {
    const fixture = abrir('u2', [vinculo(), ANA]);
    const texto = fixture.nativeElement.textContent;

    expect(fixture.nativeElement.querySelectorAll('mat-slide-toggle').length).toBe(0);
    expect(texto).not.toContain('Convidar alguém');
    expect(texto).toContain('Sair do cuidado');
  });

  it('convidar manda o e-mail e as permissões', () => {
    const fixture = abrir('u1', [vinculo()]);
    const tela = fixture.componentInstance;
    tela.form.setValue({
      email: 'ana@exemplo.com', papel: 'FAMILIAR', podeEditar: false, podeRegistrarDose: true, recebeAlertas: true,
    });

    tela.convidar();

    const req = http.expectOne('/api/pacientes/p1/convites');
    expect(req.request.body).toEqual({
      email: 'ana@exemplo.com', papel: 'FAMILIAR', podeEditar: false, podeRegistrarDose: true, recebeAlertas: true,
    });
    req.flush(ANA);
    http.expectOne('/api/pacientes/p1/vinculos').flush([vinculo(), ANA]);
  });

  it('mudar uma permissão manda as três, com a nova', () => {
    const fixture = abrir('u1', [vinculo(), ANA]);

    fixture.componentInstance.mudarPermissao(ANA as never, 'podeEditar', true);

    const req = http.expectOne('/api/vinculos/v2/permissoes');
    expect(req.request.body).toEqual({ podeEditar: true, podeRegistrarDose: true, recebeAlertas: true });
  });

  it('sair do cuidado volta para a lista de pacientes', () => {
    const fixture = abrir('u2', [vinculo(), ANA]);
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({ afterClosed: () => of(true) } as never);

    fixture.componentInstance.remover(ANA as never);

    http.expectOne('/api/vinculos/v2').flush(null);
    expect(navegar).toHaveBeenCalledWith('/pacientes');
  });

  // ---- convite para quem ainda não tem conta ----

  const NOVA = vinculo({
    id: 'v3', usuarioId: null, nome: null, email: 'nova@exemplo.com', papel: 'CUIDADOR', status: 'PENDENTE', semConta: true,
  });

  it('convite sem conta mostra o e-mail, explica e oferece mandar no WhatsApp', () => {
    const fixture = abrir('u1', [vinculo(), NOVA]);
    const card = fixture.nativeElement.querySelectorAll('mat-card')[1] as HTMLElement;

    expect(card.querySelector('strong')?.textContent).toContain('nova@exemplo.com');
    expect(card.textContent).toContain('Ainda não tem conta no app');
    const link = Array.from(card.querySelectorAll('a')).find((a) => a.textContent?.includes('Mandar no WhatsApp')) as HTMLAnchorElement;
    const mensagem =
      'Oi! Estou usando o Controle de Medicamentos para cuidar da Maria. ' +
      `Crie sua conta com o e-mail nova@exemplo.com para me ajudar: ${window.location.origin}`;
    expect(link.getAttribute('href')).toBe('https://wa.me/?text=' + encodeURIComponent(mensagem));
    expect(link.getAttribute('target')).toBe('_blank');
  });

  it('depois de convidar um e-mail sem conta, o aviso explica o que fazer', () => {
    const fixture = abrir('u1', [vinculo()]);
    const sucesso = vi.spyOn(TestBed.inject(AvisosService), 'sucesso');
    const tela = fixture.componentInstance;
    tela.form.setValue({
      email: 'nova@exemplo.com', papel: 'CUIDADOR', podeEditar: false, podeRegistrarDose: true, recebeAlertas: true,
    });

    tela.convidar();
    http.expectOne('/api/pacientes/p1/convites').flush(NOVA);
    http.expectOne('/api/pacientes/p1/vinculos').flush([vinculo(), NOVA]);

    expect(sucesso).toHaveBeenCalledWith('Convite guardado. Mande o link para a pessoa criar a conta com este e-mail.');
  });
});
