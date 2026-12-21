import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from '../core/auth/auth.service';
import { EntrarComponent } from './entrar.component';

describe('EntrarComponent', () => {
  const auth = { entrar: vi.fn() };

  function montar() {
    TestBed.configureTestingModule({
      imports: [EntrarComponent],
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    });
    const fixture = TestBed.createComponent(EntrarComponent);
    fixture.detectChanges();
    return fixture;
  }

  const botao = (el: HTMLElement) => el.querySelector('button[type=submit]') as HTMLButtonElement;

  beforeEach(() => auth.entrar.mockReset());

  it('com e-mail vazio, o botão Entrar fica desabilitado', () => {
    const fixture = montar();
    expect(botao(fixture.nativeElement).disabled).toBe(true);
  });

  it('com dados válidos, entra e vai para /hoje', () => {
    auth.entrar.mockReturnValue(of(undefined));
    const fixture = montar();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    fixture.componentInstance.form.setValue({ email: 'a@b.com', senha: '12345678' });
    fixture.detectChanges();
    botao(fixture.nativeElement).click();

    expect(auth.entrar).toHaveBeenCalledWith('a@b.com', '12345678');
    expect(navegar).toHaveBeenCalledWith('/hoje');
  });

  it('senha errada mostra a mensagem da API', () => {
    auth.entrar.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401, error: { detail: 'E-mail ou senha inválidos' } })),
    );
    const fixture = montar();

    fixture.componentInstance.form.setValue({ email: 'a@b.com', senha: 'errada123' });
    fixture.detectChanges();
    botao(fixture.nativeElement).click();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('E-mail ou senha inválidos');
  });
});
