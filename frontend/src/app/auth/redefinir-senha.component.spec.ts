import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AvisosService } from '../core/avisos.service';
import { ContaService } from '../conta/conta.service';
import { RedefinirSenhaComponent } from './redefinir-senha.component';

describe('RedefinirSenhaComponent', () => {
  const conta = { redefinir: vi.fn() };
  const avisos = { sucesso: vi.fn(), erro: vi.fn() };

  function montar(token?: string) {
    TestBed.configureTestingModule({
      imports: [RedefinirSenhaComponent],
      providers: [
        provideRouter([]),
        { provide: ContaService, useValue: conta },
        { provide: AvisosService, useValue: avisos },
      ],
    });
    const fixture = TestBed.createComponent(RedefinirSenhaComponent);
    if (token) {
      fixture.componentRef.setInput('token', token);
    }
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    conta.redefinir.mockReset();
    avisos.sucesso.mockReset();
  });

  it('sem token no link, explica e oferece pedir outro', () => {
    const fixture = montar();
    expect(fixture.nativeElement.textContent).toContain('Este link não vale mais. Peça outro.');
    expect(fixture.nativeElement.querySelector('a[href="/esqueci-senha"]')).toBeTruthy();
  });

  it('as duas senhas precisam ser iguais', () => {
    const tela = montar('tok').componentInstance;
    tela.form.setValue({ novaSenha: 'nova-senha-1', repetir: 'outra-senha' });
    expect(tela.form.hasError('diferentes')).toBe(true);
  });

  it('com sucesso, vai para Entrar com aviso', () => {
    conta.redefinir.mockReturnValue(of(undefined));
    const fixture = montar('tok');
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture.componentInstance.form.setValue({ novaSenha: 'nova-senha-1', repetir: 'nova-senha-1' });
    fixture.componentInstance.salvar();
    expect(conta.redefinir).toHaveBeenCalledWith('tok', 'nova-senha-1');
    expect(avisos.sucesso).toHaveBeenCalledWith('Senha trocada. Entre com a senha nova.');
    expect(navegar).toHaveBeenCalledWith('/entrar');
  });

  it('link vencido mostra a mensagem da API', () => {
    conta.redefinir.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 422, error: { detail: 'Este link não vale mais. Peça outro.' } })),
    );
    const fixture = montar('tok');
    fixture.componentInstance.form.setValue({ novaSenha: 'nova-senha-1', repetir: 'nova-senha-1' });
    fixture.componentInstance.salvar();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Este link não vale mais. Peça outro.');
  });
});
