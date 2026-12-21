# Front-end: base + tela Hoje — Plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Criar o projeto Angular em `frontend/` com login, menu, conexão com a API e a tela **Hoje** completa, deixando as rotas das missões F1–F5 prontas para o Felipe preencher.

**Architecture:** Angular *standalone* com *signals*, Reactive Forms e HttpClient. Os arquivos ficam em pastas por funcionalidade, espelhando o back-end. O `core/` guarda o que todas as telas usam: login, interceptor, erros e modelos da API. Em desenvolvimento, o `ng serve` repassa `/api` para `localhost:8080` (proxy). Em produção, o front é um site estático no Render e a API libera a origem dele via CORS.

**Tech Stack:** Angular 22.3 (CLI 22.3.2), Angular Material 22.3, TypeScript, Vitest (runner padrão do `ng test`), Node 22. No back-end: Spring Security CORS.

**Spec:** `docs/superpowers/specs/2026-12-21-frontend-angular-design.md`

## Global Constraints

- Tudo em português: textos da tela, nomes de componentes, services e pastas (`paciente/`, `dose/`, `auth/`), como no back-end.
- Pensado primeiro para o celular: botões com pelo menos 48px de altura, fonte base com pelo menos 16px, sem rolagem horizontal em 360px de largura.
- O front **não recalcula** regras do back-end (adesão, dias de estoque, status, atrasada). Ele só mostra os campos da API.
- Horários: mostrar a hora **como veio** da API (`2026-12-21T18:00:00-03:00` → `18:00`), cortando o texto. Nunca usar `new Date()` nem o `DatePipe` com o fuso do navegador.
- Token: guardado em `localStorage` na chave `cm.token`. O token vale 8h e o app não tem *refresh*.
- Erros: mostrar o `detail` do ProblemDetail. Quando vier `campos` (400), mostrar cada erro no campo certo.
- 401 em qualquer chamada, exceto `/api/auth/*`: apagar o token e ir para `/entrar`.
- Permissões: o back-end decide. Um 403 mostra o `detail` e nada mais.

## Review Focus

1. **Token vencido com o app aberto** (8h depois): a próxima chamada deve levar para `/entrar` sem travar a tela. Coberto pelo teste do interceptor na Task 3.
2. **Usuário sem pacientes**: a tela Hoje recebe `[]` e deve mostrar uma mensagem com o link "Cadastrar paciente", não uma tela em branco. Coberto na Task 6.
3. **Dois toques rápidos em "Tomei"**: não pode mandar duas chamadas. O botão fica desabilitado enquanto a chamada está em andamento. Coberto na Task 6.
4. **"Tomei" com estoque insuficiente**: a API responde 200 com `aviso`, e a mensagem precisa aparecer (snackbar). Coberto na Task 6.
5. **Paciente em outro fuso** (ex.: `-05:00`): o horário mostrado é o da string, sem conversão. Coberto pelo teste de `horaDe` na Task 2.

---

## Estrutura de arquivos

```
frontend/
├── proxy.conf.json                    /api → http://localhost:8080
├── src/
│   ├── environments/environment.ts    apiUrl: '' (dev, usa o proxy)
│   ├── environments/environment.prod.ts  apiUrl: 'https://<api>.onrender.com'
│   ├── styles.scss                    tema Material + regras de celular
│   └── app/
│       ├── app.config.ts              provideHttpClient(withInterceptors([...])), router, animations
│       ├── app.routes.ts              todas as rotas
│       ├── core/
│       │   ├── api.ts                 tipos da API (interfaces) + horaDe()
│       │   ├── problema.ts            lerProblema(), aplicarErrosNoFormulario()
│       │   ├── avisos.service.ts      snackbar: sucesso() / erro()
│       │   └── auth/
│       │       ├── token.store.ts     TokenStore (localStorage + signal)
│       │       ├── auth.service.ts    entrar(), cadastrar(), sair(), eu()
│       │       ├── auth.interceptor.ts  Bearer + 401
│       │       └── auth.guard.ts      logadoGuard / visitanteGuard
│       ├── layout/
│       │   └── casca.component.ts     topo + menu ☰ + navegação fixa embaixo
│       ├── auth/
│       │   ├── entrar.component.ts
│       │   └── cadastro.component.ts
│       ├── dose/
│       │   ├── dose.service.ts        agenda(), tomar(), pular()
│       │   ├── hoje.component.ts
│       │   ├── dose-card.component.ts
│       │   └── pular-dialog.component.ts
│       ├── paciente/  medicamento/  painel/  vinculo/   ← missões F1–F5
│       │   └── *.component.ts         placeholder "Em construção (missão Fx)"
backend:
  src/main/java/.../config/SegurancaConfig.java   + CORS
  src/main/resources/application.yml              app.cors.origens
  src/test/java/.../CorsIT.java
.github/workflows/ci.yml                          + job frontend
docs/deploy.md                                    + site estático
docs/missao-f1-pacientes.md                       guia da primeira missão do front
```

---

### Task 1: CORS no back-end

**Files:**
- Modify: `src/main/java/br/com/controlemedicamentos/config/SegurancaConfig.java`
- Modify: `src/main/resources/application.yml`
- Test: `src/test/java/br/com/controlemedicamentos/CorsIT.java`

**Interfaces:**
- Produces: a propriedade `app.cors.origens` (lista separada por vírgula, vinda de `${CORS_ORIGENS:http://localhost:4200}`), que o deploy configura na Task 7.

- [ ] **Step 1: Write the failing test** `CorsIT` (`@IntegracaoTest @AutoConfigureMockMvc`):
  - `preflightDaOrigemLiberadaPassa`: `OPTIONS /api/pacientes` com `Origin: http://localhost:4200`, `Access-Control-Request-Method: GET` e `Access-Control-Request-Headers: authorization,content-type` → status 200 e `Access-Control-Allow-Origin: http://localhost:4200`.
  - `origemDesconhecidaEBloqueada`: o mesmo pedido com `Origin: https://site-malicioso.com` → status 403.
- [ ] **Step 2: Run** `./mvnw -B -q verify -Dit.test=CorsIT -Dtest=NoTest -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true`. Expected: FAIL.
- [ ] **Step 3: Implement**:
  - Adicionar `.cors(Customizer.withDefaults())` no `filtroSeguranca`.
  - Criar o `@Bean CorsConfigurationSource fontesCors(@Value("${app.cors.origens}") List<String> origens)` com: `allowedOrigins = origens`, métodos `GET, POST, PUT, DELETE, OPTIONS`, headers `Authorization, Content-Type`, `maxAge 3600`, registrado em `/api/**`.
  - No yml: `app.cors.origens: ${CORS_ORIGENS:http://localhost:4200}`.
- [ ] **Step 4: Run** o mesmo comando. Expected: PASS. Depois rodar `./mvnw -B -q verify` completo. Expected: BUILD SUCCESS.
- [ ] **Step 5: Commit** `"CORS: libera o front (CORS_ORIGENS)"`.

### Task 2: Projeto Angular, tema, proxy, tipos da API e CI

**Files:**
- Create: `frontend/` (via CLI), `frontend/proxy.conf.json`, `src/environments/*`, `src/app/core/api.ts`, `src/app/core/api.spec.ts`
- Modify: `.github/workflows/ci.yml`, `.gitignore`

**Interfaces:**
- Produces, em `core/api.ts`. As interfaces espelham os records Java, com os mesmos nomes de campo:
  - `TokenResponse { accessToken: string; tokenType: string; expiresIn: number }`
  - `Usuario { id; nome; email; fusoHorario }`
  - `StatusDose = 'PENDENTE' | 'TOMADA' | 'PULADA' | 'PERDIDA'`
  - `Dose { id; medicamentoId; medicamento; concentracao: string|null; instrucoes: string|null; quantidade: number; unidade: string; horario: string; status: StatusDose; atrasada: boolean; tomadaEm: string|null; registradaPor: string|null; observacao: string|null }`
  - `Agenda { pacienteId; paciente; data; fusoHorario; resumo: { total; tomadas; puladas; perdidas; pendentes; atrasadas }; doses: Dose[] }`
  - `RegistroDose { dose: Dose; estoqueRestante: number|null; aviso: string|null }`
  - `Convite`, com os campos de `VinculoResponse`.
  - `horaDe(iso: string): string`, que devolve `HH:mm` lido direto da string.

- [ ] **Step 1: Gerar o projeto** na raiz do repositório: `npx @angular/cli@22.3.2 new frontend --style=scss --routing --ssr=false --skip-git --skip-tests=false`. Depois, `cd frontend && npx ng add @angular/material@22.3.4 --skip-confirmation` (tema azul, tipografia sim).
- [ ] **Step 2: Write the failing test** `api.spec.ts`:
  - `horaDe('2026-12-21T18:00:00-03:00') === '18:00'`
  - `horaDe('2026-12-21T07:05:00-05:00') === '07:05'`, sem converter o fuso.
  - `horaDe('2026-12-21T23:30:00.123-03:00') === '23:30'`
- [ ] **Step 3: Run** `cd frontend && npx ng test --watch=false`. Expected: FAIL (`horaDe` não existe).
- [ ] **Step 4: Implement** `api.ts`, com as interfaces e `horaDe` (substring depois do `T`, 5 caracteres).
- [ ] **Step 5: Run** os testes. Expected: PASS.
- [ ] **Step 6: Configurar o resto**:
  - `proxy.conf.json`: `{"/api": {"target": "http://localhost:8080", "secure": false}}`, ligado no `angular.json` em `serve.options.proxyConfig`.
  - Os dois arquivos de `environment`, com `fileReplacements` na configuração `production`.
  - `styles.scss`:
    - `html { font-size: 16px }`;
    - `button.mat-mdc-button-base { min-height: 48px }`;
    - `body { margin: 0 }`.
  - `index.html`: `lang="pt-BR"`, `<title>Controle de Medicamentos</title>`.
  - `ci.yml`: novo job `frontend` com `actions/setup-node@v4` (node 22, cache npm, `cache-dependency-path: frontend/package-lock.json`) e `npm ci && npx ng test --watch=false && npx ng build`, com `working-directory: frontend`.
- [ ] **Step 7: Verify** `npx ng build`. Expected: sucesso, sem erros.
- [ ] **Step 8: Commit** `"Front: projeto Angular + Material, proxy e CI"`.

### Task 3: Login: TokenStore, AuthService, interceptor e guards

**Files:**
- Create: `core/auth/token.store.ts`, `auth.service.ts`, `auth.interceptor.ts`, `auth.guard.ts` e um `*.spec.ts` para cada um
- Modify: `app.config.ts`

**Interfaces:**
- Consumes: `TokenResponse` e `Usuario` (Task 2).
- Produces:
  - `TokenStore` (`providedIn: 'root'`):
    - `token: Signal<string|null>`;
    - `logado: Signal<boolean>`;
    - `salvar(token: string): void`;
    - `apagar(): void`.
    - Lê e grava `localStorage['cm.token']` dentro de try/catch.
  - `AuthService`:
    - `entrar(email, senha): Observable<void>`;
    - `cadastrar(dados: CadastroRequest): Observable<void>`;
    - `sair(): void` (apaga o token e navega para `/entrar`);
    - `eu(): Observable<Usuario>` (`GET /api/usuarios/me`).
    - `entrar` e `cadastrar` salvam o `accessToken` recebido.
  - `CadastroRequest { nome; email; senha; aceitouTermosDeUso: boolean; aceitouTratamentoDadosSaude: boolean }`.
  - `authInterceptor: HttpInterceptorFn` e `logadoGuard`, `visitanteGuard: CanActivateFn`.

- [ ] **Step 1: Write the failing tests** (com `HttpTestingController`):
  - `token.store.spec`: `salvar('abc')` faz `logado()` virar `true` e grava em `localStorage`. `apagar()` faz `logado()` virar `false`. Um `TokenStore` novo lê o token que já estava no `localStorage`.
  - `auth.service.spec`: `entrar('a@b.com','12345678')` faz `POST /api/auth/login` com `{email, senha}`. Com a resposta `{accessToken:'t1',...}`, o `TokenStore.token()` passa a ser `'t1'`.
  - `auth.interceptor.spec`:
    - com o token `'t1'`, `GET /api/pacientes` sai com o header `Authorization: Bearer t1`;
    - sem token, sai sem header;
    - um 401 em `/api/pacientes` apaga o token e chama `router.navigateByUrl('/entrar')`;
    - um 401 em `/api/auth/login` **não** navega e o erro continua para quem chamou.
  - `auth.guard.spec`:
    - `logadoGuard` sem token devolve `UrlTree('/entrar')`, e com token devolve `true`;
    - `visitanteGuard` com token devolve `UrlTree('/hoje')`.
- [ ] **Step 2: Run** `npx ng test --watch=false`. Expected: FAIL.
- [ ] **Step 3: Implement** os quatro arquivos. O interceptor junta `environment.apiUrl` às URLs que começam com `/api`, e usa `catchError` para o 401 com `throwError` em seguida. No `app.config.ts`, adicionar `provideHttpClient(withInterceptors([authInterceptor]))`.
- [ ] **Step 4: Run** os testes. Expected: PASS.
- [ ] **Step 5: Commit** `"Front: login com token, interceptor e guards"`.

### Task 4: Erros e avisos

**Files:**
- Create: `core/problema.ts`, `core/problema.spec.ts`, `core/avisos.service.ts`

**Interfaces:**
- Produces:
  - `lerProblema(erro: unknown): { mensagem: string; campos: Record<string,string> }`:
    - lê `HttpErrorResponse.error.detail` e `.campos`;
    - status 0 vira `'Sem conexão com o servidor. Verifique sua internet.'`;
    - qualquer outro caso sem `detail` vira `'Algo deu errado. Tente de novo.'`.
  - `aplicarErrosNoFormulario(form: FormGroup, campos: Record<string,string>): void`: para cada campo, chama `form.get(nome)?.setErrors({ servidor: msg })`.
  - `AvisosService`: `sucesso(msg)` e `erro(msg)`. Usam `MatSnackBar`, ficam 4s, na posição `bottom`, com a classe `aviso-erro` no erro.

- [ ] **Step 1: Write the failing test** `problema.spec`:
  - um 422 com `{detail:'Escolha entre 1 e 90 dias'}` dá `mensagem === 'Escolha entre 1 e 90 dias'` e `campos === {}`;
  - um 400 com `{detail:'Corrija os campos indicados', campos:{nome:'não deve estar em branco'}}` devolve os campos;
  - status 0 dá a mensagem de conexão;
  - `aplicarErrosNoFormulario` coloca `errors.servidor` no controle `nome`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run.** Expected: PASS.
- [ ] **Step 5: Commit** `"Front: tratamento de erros da API"`.

### Task 5: Casca do app, rotas e telas Entrar / Criar conta

**Files:**
- Create: `layout/casca.component.ts`, `auth/entrar.component.ts`, `auth/cadastro.component.ts` e os specs dessas duas telas
- Create: placeholders `paciente/pacientes.component.ts`, `paciente/paciente-detalhe.component.ts`, `vinculo/convites.component.ts`
- Modify: `app.routes.ts`

**Interfaces:**
- Consumes: `AuthService`, guards (Task 3), `lerProblema` e `aplicarErrosNoFormulario` (Task 4).
- Produces, em `app.routes.ts`:
  - `/entrar` e `/cadastro`, com `visitanteGuard`.
  - Dentro da casca, com `logadoGuard`:
    - `/hoje`;
    - `/pacientes` (missão F1);
    - `/pacientes/:id` (abas para F2–F5);
    - `/convites` (missão F5).
  - `''` e `**` redirecionam para `/hoje`.

- [ ] **Step 1: Write the failing tests**:
  - `entrar.component.spec`:
    - com e-mail vazio, o botão "Entrar" fica desabilitado;
    - com dados válidos, chama `AuthService.entrar` e navega para `/hoje`;
    - um erro 401 `{detail:'E-mail ou senha inválidos'}` mostra esse texto na tela.
  - `cadastro.component.spec`:
    - sem marcar as duas caixas de consentimento, o botão fica desabilitado;
    - um 409 mostra o `detail`;
    - um 400 com `campos.senha` mostra o erro embaixo do campo senha.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement**:
  - **Entrar:** e-mail e senha, Reactive Forms com `Validators.required` e `email`, botão "Entrar" largura total, link "Criar conta".
  - **Cadastro:** nome, e-mail, senha (mínimo 8), dois checkboxes (`aceitouTermosDeUso` e `aceitouTratamentoDadosSaude`, ambos `requiredTrue`) e o botão "Criar conta".
  - Os dois mostram o `mensagem` de `lerProblema` acima do botão.
  - **Casca:**
    - `mat-toolbar` com o título da tela e o menu ☰, que mostra o nome de `eu()` e o botão "Sair";
    - `<router-outlet>`;
    - `nav` fixo embaixo com 3 links (Hoje, Pacientes, Convites), usando ícones Material `today`, `group` e `mail` e o rótulo em texto.
  - **Placeholders:** um `mat-card` com "Em construção — missão Fx".
- [ ] **Step 4: Run.** Expected: PASS.
- [ ] **Step 5: Verify manualmente** com `npx ng serve` e o back-end rodando. Ver as telas em 360px de largura com o DevTools: criar uma conta leva para `/hoje`, "Sair" volta para `/entrar`, e um F5 em `/hoje` com o token salvo continua logado.
- [ ] **Step 6: Commit** `"Front: casca, rotas, entrar e criar conta"`.

### Task 6: Tela Hoje

**Files:**
- Create: `dose/dose.service.ts`, `dose/hoje.component.ts`, `dose/dose-card.component.ts`, `dose/pular-dialog.component.ts` e os specs `dose.service.spec.ts` e `hoje.component.spec.ts`

**Interfaces:**
- Consumes: `Agenda`, `Dose`, `RegistroDose`, `horaDe` (Task 2), `AvisosService` e `lerProblema` (Task 4).
- Produces: `DoseService`:
  - `agenda(data?: string): Observable<Agenda[]>` (`GET /api/agenda?data=`);
  - `tomar(id): Observable<RegistroDose>` (`POST /api/doses/{id}/tomar` com `{}`);
  - `pular(id, motivo): Observable<RegistroDose>`;
  - `convitesPendentes(): Observable<Convite[]>` (`GET /api/convites`).

Comportamento da tela:
- **Topo:** a data, com setas ◀ ▶ para trocar de dia. O padrão é hoje, sem mandar o parâmetro.
- **Faixa de convites:** se `convitesPendentes()` não vier vazio, mostrar "Você tem N convite(s)" com link para `/convites`.
- **Lista das doses:**
  - junta as doses de todas as agendas numa lista só, ordenada por `horario` (comparando a string);
  - as atrasadas vão primeiro, com borda vermelha e "⚠ atrasada";
  - cada card mostra `horaDe(horario)`, o medicamento, o paciente, a quantidade e a unidade em minúsculo, e as instruções, se houver.
- **Status do card:**
  - `PENDENTE`: botões **Tomei** (`mat-flat-button`) e **Pulei** (`mat-stroked-button`);
  - `TOMADA`: "✓ Tomada às HH:mm por Nome";
  - `PULADA`: "Pulada: motivo";
  - `PERDIDA`: "Não registrada", com os dois botões, porque o back-end aceita registrar a dose depois.
- **Tomei:**
  - desabilita os botões do card enquanto a chamada está em andamento;
  - troca a dose no lugar pela `dose` da resposta;
  - se vier `aviso`, chama `avisos.erro(aviso)`; se não, chama `avisos.sucesso('Dose registrada')`.
- **Pulei:**
  - abre `PularDialog`, com o campo "Motivo" obrigatório (máximo de 255 caracteres);
  - ao confirmar, chama `pular` e troca a dose no lugar.
- **Erros** (403, 422): chama `avisos.erro(lerProblema(e).mensagem)`.
- **Vazio:**
  - se a API devolver `[]`, mostrar "Você ainda não acompanha nenhum paciente" com o botão "Cadastrar paciente" (→ `/pacientes`);
  - se houver pacientes mas nenhuma dose no dia, mostrar "Nenhuma dose neste dia".

- [ ] **Step 1: Write the failing tests**:
  - `dose.service.spec`: `agenda('2026-12-21')` chama `GET /api/agenda?data=2026-12-21`, e `agenda()` chama sem parâmetro.
  - `hoje.component.spec` (com um `DoseService` falso):
    - com duas agendas (Maria: 20:00 pendente; João: 08:00 atrasada), o primeiro card é o do João e mostra "08:00" e "atrasada";
    - clicar em "Tomei" chama `tomar` **uma vez**, mesmo com dois cliques antes da resposta;
    - quando a resposta tem `aviso: 'O estoque registrado não tinha o suficiente'`, `avisos.erro` é chamado com esse texto;
    - uma agenda vazia (`[]`) mostra "Você ainda não acompanha nenhum paciente";
    - com `convitesPendentes` devolvendo 1 convite, aparece "Você tem 1 convite".
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement.** O estado fica em `signal<Dose & {paciente: string}[]>`, e a lista ordenada sai de um `computed`.
- [ ] **Step 4: Run.** Expected: PASS.
- [ ] **Step 5: Verify manualmente** com o back-end rodando, seguindo o roteiro do Swagger: cadastrar paciente, remédio e receita pelo Swagger. Na tela Hoje, marcar Tomei, conferir o estoque baixando no Swagger e pular a outra dose. Tudo em 360px.
- [ ] **Step 6: Commit** `"Front: tela Hoje (agenda, tomei, pulei)"`.

### Task 7: Deploy e guia da missão F1

**Files:**
- Modify: `docs/deploy.md`, `README.md`
- Create: `docs/missao-f1-pacientes.md`, e `render.yaml` se o deploy atual usar Blueprint

**Interfaces:**
- Consumes: `CORS_ORIGENS` (Task 1) e `environment.prod.ts` (Task 2).

- [ ] **Step 1:** Em `deploy.md`, adicionar o passo a passo do site estático no Render:
  - build `cd frontend && npm ci && npx ng build`;
  - pasta de publicação `frontend/dist/frontend/browser`;
  - regra de *rewrite* `/* → /index.html`, para as rotas do Angular funcionarem no F5;
  - configurar `CORS_ORIGENS` na API com a URL do site;
  - colocar a URL da API em `environment.prod.ts`.
- [ ] **Step 2:** No README, adicionar uma seção "Front-end" com:
  - como rodar: `cd frontend`, `npm install`, `npx ng serve`, com o back-end ligado, e abrir `http://localhost:4200`;
  - a tabela de status das missões F1–F5.
- [ ] **Step 3:** Escrever `docs/missao-f1-pacientes.md` no mesmo tom da `missao-1-pacientes.md`. Conteúdo:
  - criar `PacienteService` (`listar()` e `criar()`) e as interfaces `Paciente` e `PacienteRequest` em `core/api.ts`;
  - a tela `pacientes.component` com a lista de cards e o formulário "Novo paciente";
  - qual teste escrever;
  - como ver funcionando.
  - Mostrar a tela Hoje como modelo e explicar cada conceito novo (componente, signal, service, injeção) comparando com o Spring.
- [ ] **Step 4: Verify** `cd frontend && npx ng test --watch=false && npx ng build` e `./mvnw -B -q verify`. Expected: tudo verde.
- [ ] **Step 5: Commit** `"Docs: deploy do front e guia da missão F1"` e dar push no branch.
