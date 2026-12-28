import { signal } from '@angular/core';
import { AvisosCelularService } from './avisos-celular.service';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { AuthService } from '../core/auth/auth.service';
import { TokenStore } from '../core/auth/token.store';
import { AvisosService } from '../core/avisos.service';
import { ContaService } from './conta.service';
import { MinhaContaComponent } from './minha-conta.component';

describe('MinhaContaComponent', () => {
  const conta = { alterarDados: vi.fn(), trocarSenha: vi.fn(), baixarDados: vi.fn(), excluir: vi.fn() };
  const avisos = { sucesso: vi.fn(), erro: vi.fn() };
  const dialogo = { open: vi.fn() };

  function montar() {
    TestBed.configureTestingModule({
      imports: [MinhaContaComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: { eu: () => of({ id: 'u1', nome: 'Felipe', email: 'felipe@x.com', fusoHorario: 'America/Sao_Paulo' }) } },
        { provide: ContaService, useValue: conta },
        { provide: AvisosService, useValue: avisos },
        { provide: MatDialog, useValue: dialogo },
        { provide: AvisosCelularService, useValue: { situacao: signal('desligado'), ligar: vi.fn(), desligar: vi.fn() } },
      ],
    });
    const fixture = TestBed.createComponent(MinhaContaComponent);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    Object.values(conta).forEach((f) => f.mockReset());
    Object.values(avisos).forEach((f) => f.mockReset());
    dialogo.open.mockReset();
  });

  it('preenche com os dados da conta e só pede a senha quando o e-mail muda', () => {
    const fixture = montar();
    const tela = fixture.componentInstance;
    expect(tela.dados.getRawValue()).toEqual({ nome: 'Felipe', email: 'felipe@x.com', senhaAtual: '' });
    // Só o primeiro formulário (Meus dados): o de trocar a senha também tem "senhaAtual"
    const campoSenha = () => fixture.nativeElement.querySelector('form').querySelector('input[formcontrolname=senhaAtual]');
    expect(campoSenha()).toBeNull();

    tela.dados.controls.email.setValue('novo@x.com');
    fixture.detectChanges();
    expect(campoSenha()).toBeTruthy();
    expect(tela.dados.controls.senhaAtual.hasError('required')).toBe(true);
  });

  it('salvar manda nome e e-mail (sem senha se o e-mail não mudou)', () => {
    conta.alterarDados.mockReturnValue(of({ id: 'u1', nome: 'Felipe Souza', email: 'felipe@x.com' }));
    const tela = montar().componentInstance;
    tela.dados.controls.nome.setValue('Felipe Souza');
    tela.salvarDados();
    expect(conta.alterarDados).toHaveBeenCalledWith({ nome: 'Felipe Souza', email: 'felipe@x.com', senhaAtual: null });
    expect(avisos.sucesso).toHaveBeenCalledWith('Dados salvos');
  });

  it('trocar a senha avisa e limpa o formulário', () => {
    conta.trocarSenha.mockReturnValue(of({}));
    const tela = montar().componentInstance;
    tela.senha.setValue({ senhaAtual: 'velha-123', novaSenha: 'nova-senha-1' });
    tela.trocarSenha();
    expect(conta.trocarSenha).toHaveBeenCalledWith('velha-123', 'nova-senha-1');
    expect(avisos.sucesso).toHaveBeenCalledWith('Senha trocada. Os outros aparelhos vão pedir para entrar de novo.');
    expect(tela.senha.getRawValue()).toEqual({ senhaAtual: '', novaSenha: '' });
  });

  it('baixar meus dados baixa o arquivo meus-dados.json', () => {
    conta.baixarDados.mockReturnValue(of(new Blob(['{}'])));
    const criar = vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:x');
    vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => undefined);
    const clique = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      expect(this.download).toBe('meus-dados.json');
      expect(this.href).toBe('blob:x');
    });

    montar().componentInstance.baixarDados();

    expect(criar).toHaveBeenCalled();
    expect(clique).toHaveBeenCalledTimes(1);
    clique.mockRestore();
  });

  it('depois de trocar a senha os campos não ficam vermelhos', () => {
    conta.trocarSenha.mockReturnValue(of({}));
    const fixture = montar();
    fixture.componentInstance.senha.setValue({ senhaAtual: 'velha-123', novaSenha: 'nova-senha-1' });
    fixture.detectChanges();
    const form = fixture.nativeElement.querySelectorAll('form')[1] as HTMLFormElement;
    form.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(conta.trocarSenha).toHaveBeenCalled();
    expect(form.querySelectorAll('.mat-form-field-invalid').length).toBe(0);
  });

  it('excluir: pede a senha no diálogo, exclui e volta para Entrar', () => {
    dialogo.open.mockReturnValue({ afterClosed: () => of('minha-senha') });
    conta.excluir.mockReturnValue(of(undefined));
    const fixture = montar();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const tokens = TestBed.inject(TokenStore);
    tokens.salvar('t');

    fixture.componentInstance.excluirConta();

    expect(conta.excluir).toHaveBeenCalledWith('minha-senha');
    expect(tokens.token()).toBeNull();
    expect(navegar).toHaveBeenCalledWith('/entrar');
  });

  it('excluir cancelado não faz nada', () => {
    dialogo.open.mockReturnValue({ afterClosed: () => of(undefined) });
    montar().componentInstance.excluirConta();
    expect(conta.excluir).not.toHaveBeenCalled();
  });

  it('tem o bloco Avisos neste celular', () => {
    const fixture = montar();
    expect(fixture.nativeElement.textContent).toContain('Avisos neste celular');
    expect(fixture.nativeElement.querySelector('app-avisos-celular')).toBeTruthy();
  });
});
