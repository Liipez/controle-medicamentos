# Missão F1: tela de Pacientes

**Objetivo:** na aba **Pacientes**, o cuidador vê os pacientes dele e cadastra um novo.
Tocar num paciente abre a página dele (`/pacientes/:id`, que por enquanto mostra "Em construção").

Você já fez isso no back-end (Missão 1). Agora é o outro lado: a tela que usa aquelas rotas.

## O que a tela faz

```
┌──────────────────────────┐
│ Pacientes                │
│ ┌──────────────────────┐ │
│ │ Maria da Silva     › │ │  ← toque: abre /pacientes/{id}
│ │ 10/03/1945           │ │
│ └──────────────────────┘ │
│ ┌──────────────────────┐ │
│ │ João Souza         › │ │
│ └──────────────────────┘ │
│                          │
│ Novo paciente            │
│ [ Nome               ]   │
│ [ Data de nascimento ]   │
│ [ Observações        ]   │
│ [      Cadastrar     ]   │
└──────────────────────────┘
```

- Ao abrir, chama `GET /api/pacientes` e mostra um card por paciente.
- Sem pacientes: mostrar "Nenhum paciente ainda. Cadastre o primeiro abaixo."
- O formulário chama `POST /api/pacientes`. Quando dá certo:
  - o paciente novo aparece na lista;
  - o formulário fica limpo;
  - aparece o aviso "Paciente cadastrado".
- Se der erro, a mensagem da API aparece. Um erro de campo (400) aparece embaixo do campo certo.

## Angular para quem sabe Spring

| Você já conhece (Spring) | No Angular |
|---|---|
| `@Service` + injeção pelo construtor | `@Injectable({ providedIn: 'root' })` + `inject(Classe)` |
| `record PacienteResponse(...)` | `interface Paciente { ... }` (só o formato, sem código) |
| `@Valid` + `@NotBlank` | `Validators.required` no formulário |
| Controller que devolve JSON | **Componente**: um arquivo `.ts` (o que a tela faz) + um `.html` (o que a tela mostra) |
| Variável de instância | **signal**: `nome = signal('')`, lido com `nome()`. Quando muda, a tela se atualiza sozinha |
| `RestTemplate` / chamada HTTP | `HttpClient`. Ele devolve um `Observable`, e você usa `.subscribe({ next, error })` para pegar a resposta |

## Peças que já existem (use-as!)

| Peça | Onde |
|---|---|
| **Modelo completo para copiar** (service + componente + testes) | `frontend/src/app/dose/` (tela Hoje) |
| O componente que você vai preencher | `frontend/src/app/paciente/pacientes.component.ts` |
| Os formatos da API (`Dose`, `Agenda`...) | `frontend/src/app/core/api.ts` |
| Mostrar o erro da API na tela | `lerProblema(erro)` e `aplicarErrosNoFormulario(form, campos)` em `core/problema.ts` |
| Aviso rápido embaixo da tela | `AvisosService` (`sucesso('...')`, `erro('...')`) |
| Formulário com validação | `frontend/src/app/auth/cadastro.component.ts` |
| O token no header | Já é automático (o interceptor). Você não precisa fazer nada |

## O que você vai criar ou mudar

1. Em **`core/api.ts`**, adicionar as duas interfaces, com os mesmos campos dos records do back-end:
   ```ts
   export interface Paciente { id: string; nome: string; dataNascimento: string | null; observacoes: string | null; }
   export interface PacienteRequest { nome: string; dataNascimento: string | null; observacoes: string | null; }
   ```
2. Criar **`paciente/paciente.service.ts`**, com `listar(): Observable<Paciente[]>` e
   `criar(dados: PacienteRequest): Observable<Paciente>`. O `dose/dose.service.ts` é o modelo.
3. Preencher **`paciente/pacientes.component.ts`** (e criar o `.html`):
   - um `signal<Paciente[] | null>` com a lista, carregada no `ngOnInit`;
   - um formulário com `nome` (obrigatório, máximo de 120), `dataNascimento` (opcional) e `observacoes` (opcional, máximo de 1000);
   - cada card com `routerLink` para `/pacientes/{{ p.id }}`.
4. Criar **`paciente/paciente.service.spec.ts`** e **`paciente/pacientes.component.spec.ts`**,
   copiando o estilo de `dose/dose.service.spec.ts` e `dose/hoje.component.spec.ts`.

> Dica: a data vem da API como `"1945-03-10"`. Para mostrar `10/03/1945`, faça
> `data.split('-').reverse().join('/')`. É mais simples e não tem problema de fuso.

## Como ver funcionando

1. Ligue o back-end (`docker compose up -d` + rodar o app no IntelliJ).
2. No terminal, rode `cd frontend` e depois `npx ng serve`.
3. Abra http://localhost:4200, entre e toque em **Pacientes**.
4. Abra o DevTools do Chrome (F12) e ligue o modo celular (Ctrl + Shift + M) para ver como fica no telefone.

Para rodar os testes: `npx ng test` (fica rodando e repete os testes a cada arquivo salvo).

## Pronto quando

- [ ] A lista mostra os pacientes que você já cadastrou pelo Swagger
- [ ] Cadastrar um paciente faz ele aparecer na lista sem recarregar a página
- [ ] Nome vazio não deixa clicar em Cadastrar
- [ ] Tocar no paciente abre `/pacientes/{id}`
- [ ] Na tela Hoje, "Cadastrar paciente" leva para essa tela
- [ ] Testes: o service chama as rotas certas, e a tela mostra a lista e a mensagem de "nenhum paciente"
- [ ] Fica bom em 360px de largura (modo celular do DevTools)
