import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { AvisosService } from '../core/avisos.service';
import { AvisosCelularComponent } from './avisos-celular.component';
import { AvisosCelularService, SituacaoAvisos } from './avisos-celular.service';

describe('AvisosCelularComponent', () => {
  const avisos = { sucesso: vi.fn(), erro: vi.fn() };

  function montar(situacao: SituacaoAvisos, ligar = vi.fn(async () => undefined), desligar = vi.fn(async () => undefined)) {
    avisos.sucesso.mockReset();
    avisos.erro.mockReset();
    TestBed.configureTestingModule({
      imports: [AvisosCelularComponent],
      providers: [
        { provide: AvisosCelularService, useValue: { situacao: signal(situacao), ligar, desligar } },
        { provide: AvisosService, useValue: avisos },
      ],
    });
    const fixture = TestBed.createComponent(AvisosCelularComponent);
    fixture.detectChanges();
    return fixture;
  }

  const botao = (el: HTMLElement, texto: string) =>
    Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes(texto)) as HTMLButtonElement;

  it('sem suporte', () => {
    expect(montar('sem-suporte').nativeElement.textContent).toContain('Este navegador não recebe avisos');
  });

  it('iPhone sem o app instalado: ensina a instalar', () => {
    expect(montar('instalar-no-iphone').nativeElement.textContent).toContain(
      'No iPhone, primeiro instale o app: toque em Compartilhar e depois em Adicionar à Tela de Início.',
    );
  });

  it('desligado: botão para ligar', async () => {
    const ligar = vi.fn(async () => undefined);
    const fixture = montar('desligado', ligar);

    botao(fixture.nativeElement, 'Receber avisos neste celular').click();
    await fixture.whenStable();

    expect(ligar).toHaveBeenCalled();
    expect(avisos.sucesso).toHaveBeenCalledWith('Avisos ligados neste celular');
  });

  it('erro ao ligar aparece para a pessoa', async () => {
    const fixture = montar('desligado', vi.fn(async () => {
      throw new Error('Os avisos no celular ainda não estão ligados no servidor.');
    }));

    botao(fixture.nativeElement, 'Receber avisos neste celular').click();
    await fixture.whenStable();

    expect(avisos.erro).toHaveBeenCalledWith('Os avisos no celular ainda não estão ligados no servidor.');
  });

  it('ligado: mostra e deixa desligar', async () => {
    const desligar = vi.fn(async () => undefined);
    const fixture = montar('ligado', undefined, desligar);
    expect(fixture.nativeElement.textContent).toContain('Avisos ligados neste celular');

    botao(fixture.nativeElement, 'Desligar').click();
    await fixture.whenStable();

    expect(desligar).toHaveBeenCalled();
  });

  it('bloqueado: explica onde liberar', () => {
    expect(montar('bloqueado').nativeElement.textContent).toContain(
      'Os avisos estão bloqueados nas configurações do navegador.',
    );
  });
});
