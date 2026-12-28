import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { ContaService } from '../conta/conta.service';
import { EsqueciSenhaComponent } from './esqueci-senha.component';

describe('EsqueciSenhaComponent', () => {
  it('depois de pedir, mostra a mesma mensagem para qualquer e-mail', () => {
    const conta = { esqueci: vi.fn().mockReturnValue(of(undefined)) };
    TestBed.configureTestingModule({
      imports: [EsqueciSenhaComponent],
      providers: [provideRouter([]), { provide: ContaService, useValue: conta }],
    });
    const fixture = TestBed.createComponent(EsqueciSenhaComponent);
    fixture.detectChanges();

    fixture.componentInstance.form.setValue({ email: 'quem@x.com' });
    fixture.componentInstance.pedir();
    fixture.detectChanges();

    expect(conta.esqueci).toHaveBeenCalledWith('quem@x.com');
    expect(fixture.nativeElement.textContent).toContain(
      'Se houver uma conta com este e-mail, mandamos um link para criar uma senha nova.',
    );
  });
});
