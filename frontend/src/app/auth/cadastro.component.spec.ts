import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { throwError } from 'rxjs';
import { AuthService } from '../core/auth/auth.service';
import { CadastroComponent } from './cadastro.component';

describe('CadastroComponent', () => {
  const auth = { cadastrar: vi.fn() };

  function montar() {
    TestBed.configureTestingModule({
      imports: [CadastroComponent],
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    });
    const fixture = TestBed.createComponent(CadastroComponent);
    fixture.detectChanges();
    return fixture;
  }

  const preenchido = {
    nome: 'Ana',
    email: 'ana@b.com',
    senha: '12345678',
    aceitouTermosDeUso: true,
    aceitouTratamentoDadosSaude: true,
  };
  const botao = (el: HTMLElement) => el.querySelector('button[type=submit]') as HTMLButtonElement;

  beforeEach(() => auth.cadastrar.mockReset());

  it('sem aceitar os dois consentimentos, não deixa criar a conta', () => {
    const fixture = montar();
    fixture.componentInstance.form.setValue({ ...preenchido, aceitouTratamentoDadosSaude: false });
    fixture.detectChanges();
    expect(botao(fixture.nativeElement).disabled).toBe(true);
  });

  it('e-mail já cadastrado (409) mostra a mensagem da API', () => {
    auth.cadastrar.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 409, error: { detail: 'Este e-mail já está cadastrado' } })),
    );
    const fixture = montar();
    fixture.componentInstance.form.setValue(preenchido);
    fixture.detectChanges();
    botao(fixture.nativeElement).click();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Este e-mail já está cadastrado');
  });

  it('erro de campo (400) aparece embaixo do campo senha', () => {
    auth.cadastrar.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 400,
            error: { detail: 'Corrija os campos indicados', campos: { senha: 'senha muito fraca' } },
          }),
      ),
    );
    const fixture = montar();
    fixture.componentInstance.form.setValue(preenchido);
    fixture.detectChanges();
    botao(fixture.nativeElement).click();
    fixture.detectChanges();

    const campoSenha = fixture.nativeElement.querySelector('[data-campo=senha]') as HTMLElement;
    expect(campoSenha.textContent).toContain('senha muito fraca');
  });
});
