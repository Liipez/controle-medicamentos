# Front-end em Angular: design

Data: 21/12/2026 · Status: aguardando aprovação do Felipe

## Por que

O back-end está pronto e testado (126 testes, todas as rotas funcionando no Swagger).
Felipe quer ser **full-stack**, então o portfólio precisa das telas que usam essa API.
O app deve funcionar de verdade para quem cuida de um idoso, não ser só uma vitrine.

**Quem usa:** o cuidador ou familiar, **no celular**. O uso típico é abrir o app de
manhã, ver as doses do dia, marcar "tomei" e, de vez em quando, conferir se algum
remédio está acabando.

## Objetivos

- Telas para tudo o que o back-end já faz, pensadas **primeiro para o celular**.
- Estrutura organizada **por funcionalidade**, com a mesma "cara" do back-end
  (`paciente/`, `dose/`, `medicamento/`...).
- Felipe aprender Angular fazendo: eu monto a base e as partes difíceis, e ele faz
  telas em missões, com ajuda.
- Ficar no ar junto com o back-end, com um link para colocar no currículo.

## Fora do escopo (por enquanto)

- Notificação no celular (push) e funcionamento offline (PWA).
- App nativo (loja de aplicativos).
- Telas de LGPD (baixar meus dados, apagar conta). As rotas existem e entram depois.
- Configurar "avisar com X dias de antecedência" do estoque. O padrão do back-end basta.
- Editar paciente ou remédio. O back-end não tem essas rotas; dá para desativar o remédio e cadastrar de novo.
- Inglês e modo escuro.

## O que seria um fracasso, mesmo funcionando

- O front **recalcular regras** que são do back-end (adesão, dias de estoque, status da dose).
  O back-end é a fonte da verdade, e o front só mostra.
- Mostrar **horário errado** por causa de fuso. O back-end já devolve os horários no fuso
  do paciente (ex.: `2026-12-21T18:00:00-03:00`). O front mostra a hora **como veio**,
  sem converter para o fuso do navegador.
- Tela que quebra ou exige zoom no celular.
- Erro aparecendo como "Error 422" em vez da mensagem em português que o back-end já manda.

## Abordagens consideradas

| | React + TypeScript | **Angular (escolhido)** |
|---|---|---|
| Mercado | Mais vagas no geral | Muito comum junto com Java (bancos, saúde, consultorias) |
| Formulários, HTTP, rotas | Uma biblioteca para cada coisa | Já vem tudo pronto |
| Parecido com o Spring | Pouco | Muito: services, injeção pelo construtor, organização por pasta |
| Curva de aprendizado | Menor no começo | Maior no começo |

**Escolha do Felipe: Angular.** Motivo: combina com o estilo do app (cheio de
formulários e dados), com o back-end em Spring e com o mercado Java.

## Decisões já tomadas

- **Angular**, na pasta `frontend/` dentro deste mesmo repositório.
- Pensado primeiro para o **celular**, todo em **português**.
- **Divisão do trabalho:** eu faço a base e as partes difíceis, e o Felipe faz telas em missões.

## Telas

```
┌──────────────────────────┐
│ Hoje · seg 21/12      ☰  │
├──────────────────────────┤
│ ⚠ 08:00  Losartana 50mg  │  ← atrasada: em vermelho, no topo
│   Maria · 1 comprimido   │
│   [ Tomei ]  [ Pulei ]   │
├──────────────────────────┤
│ 18:00  Losartana 50mg  ✓ │  ← tomada: discreta
├──────────────────────────┤
│ 20:00  Losartana 50mg    │
│   [ Tomei ]  [ Pulei ]   │
├──────────────────────────┤
│ Hoje  Pacientes  Pessoas │  ← menu fixo embaixo
└──────────────────────────┘
```

1. **Entrar / Criar conta**
   - Rotas: `POST /api/auth/login` e `POST /api/auth/cadastro`.
   - O cadastro tem as duas caixas de consentimento da LGPD, obrigatórias.
2. **Hoje** (tela inicial depois de entrar)
   - Rota: `GET /api/agenda`, que traz as doses de hoje de **todos** os pacientes.
   - Ordenada por horário, com o nome do paciente em cada dose.
   - Doses atrasadas em destaque.
   - **Tomei:** `POST /api/doses/{id}/tomar`.
   - **Pulei:** abre um campo de motivo e chama `POST /api/doses/{id}/pular`.
   - Se a resposta de "tomei" trouxer `aviso` (estoque insuficiente), mostrar a mensagem.
   - Um seletor de data permite ver outro dia.
3. **Pacientes**
   - Lista com `GET /api/pacientes` e cadastro com `POST /api/pacientes`.
   - Ao tocar num paciente, abre a página dele, com abas:
     - **Remédios:**
       - Lista com `GET /api/pacientes/{id}/medicamentos`, mostrando estoque, dias restantes e um selo "acabando".
       - Cadastro de remédio.
       - Detalhe do remédio:
         - "Comprei mais": `POST .../estoque/entradas`.
         - "Corrigir quantidade": `POST .../estoque/ajustes`.
         - Histórico do estoque: `GET .../estoque`.
         - Desativar o remédio.
     - **Receita** (no detalhe do remédio):
       - Ver as receitas: `GET .../posologias`.
       - Cadastrar receita nos dois formatos, horários fixos ou "de X em X horas": `POST .../posologias`.
       - Encerrar uma receita.
     - **Painel:**
       - Dados de `GET /api/pacientes/{id}/painel?dias=7|30`.
       - Mostra a adesão geral em %, um gráfico de barras por dia, a adesão por remédio e a lista "acabando".
       - Botão **Baixar relatório PDF**: `GET /api/pacientes/{id}/relatorio`.
     - **Pessoas:**
       - Lista com `GET .../vinculos`.
       - Convidar por e-mail, só para o responsável.
       - Mudar permissões e remover pessoas.
       - Sair do cuidado de um paciente.
4. **Convites recebidos**
   - Rota: `GET /api/convites`, com os botões aceitar e recusar.
   - Aparece como aviso na tela Hoje quando houver convite pendente, e também no menu.
5. **Menu ☰**
   - Nome do usuário (`GET /api/usuarios/me`) e o botão Sair.

## Regras que valem para todas as telas

- **Login:**
  - O token vale **8 horas**.
  - Ele fica guardado no navegador, para o usuário não ter que entrar de novo a cada vez que abre o app.
  - Um **interceptor** coloca `Authorization: Bearer ...` em toda chamada, fazendo o papel do Authorize do Swagger.
  - Qualquer resposta **401** apaga o token e volta para "Entrar".
- **Erros:**
  - O back-end responde no formato ProblemDetail.
  - Na tela aparece o campo `detail`.
  - Quando a resposta é 400 com `campos`, cada erro aparece embaixo do campo certo do formulário.
- **Permissões:**
  - Um botão que o usuário não pode usar (por exemplo, "Tomei" sem permissão de registrar dose) pode até aparecer.
  - Se o back-end responder **403**, mostrar a mensagem dele. O back-end decide.
- **Celular:**
  - Botões com pelo menos 48px de altura.
  - Letra com pelo menos 16px.
  - Bom contraste, pensando que um familiar mais velho também pode usar.

## Escolhas minhas (o Felipe pode trocar)

- **Angular na versão estável mais recente**, no estilo moderno:
  - componentes *standalone*;
  - *signals* para o estado da tela;
  - Reactive Forms para os formulários;
  - HttpClient com interceptor.
- **Angular Material** para os componentes (botões, campos, abas, menus). É a biblioteca
  oficial, já vem pronta para celular e é acessível.
- **Gráfico do painel feito com HTML/CSS simples** (barrinhas), sem biblioteca de gráficos.
  Um gráfico de 7 a 30 barras não precisa de mais que isso, e é uma coisa a menos para aprender.
- **Desenvolvimento local:** o servidor do Angular repassa `/api` para `localhost:8080`
  (proxy), então não precisa de CORS na máquina do Felipe.
- **Produção:**
  - O front sobe no Render como **site estático**, separado da API.
  - O back-end ganha a configuração de **CORS**, liberando só o endereço do front, lido de uma variável de ambiente.
  - Esse é o jeito mais comum no mercado (front e API separados).
- **CI:** o GitHub Actions passa a compilar e testar o front também.

## Missões

| Quem | O quê |
|---|---|
| Eu | Base: criar o projeto, tema, menu, rotas, login/cadastro, interceptor, tratamento de erro, services da API, proxy, CORS, CI |
| Eu | Tela **Hoje** completa, como modelo para as outras |
| Felipe (F1) | Pacientes: lista e cadastro |
| Felipe (F2) | Remédios: lista, cadastro, "comprei mais" |
| Felipe (F3) | Receita: cadastrar e ver horários |
| Felipe (F4) | Painel |
| Felipe (F5) | Pessoas e convites |

Cada missão terá um guia em `docs/` com o passo a passo, igual à missão 1 do back-end.
Se o Felipe pedir, eu faço a missão por ele.

## O que fica para quem for construir

- Nomes de pastas e componentes dentro de cada funcionalidade.
- Cores exatas do tema (algo calmo, azul ou verde, com bom contraste).
- Quais testes escrever. O mínimo é testar o interceptor, o service de login e a tela Hoje.
- Detalhes do deploy no Render, documentados em `docs/deploy.md`.
