# Etapa 1: fechar as lacunas do que já existe

Data: 27/12/2026. Aprovado pelo Felipe na conversa ("pode começar").

## Por quê

O app vai ser **usado de verdade** por uma família (idoso + cuidadores). Hoje ele trava nos erros
do dia a dia: um nome digitado errado não se corrige, um "Tomei" sem querer não se desfaz, um
parente sem conta não pode ser convidado. Esta etapa fecha essas lacunas antes de qualquer
funcionalidade nova (as ideias novas estão em `docs/ideias.md`).

## Objetivos

1. Tudo o que se cria no app também se **corrige** (editar) ou se **desfaz**.
2. Tudo o que o back-end já oferece tem **tela**.
3. A conta da pessoa é dela: mudar dados, trocar senha, recuperar senha, baixar dados, excluir.

**Fora do escopo:** notificação no celular, modo tela grande, linha do tempo, calendário e as
outras ideias de `docs/ideias.md`; deploy.

**Antiobjetivos** (seria um fracasso mesmo funcionando):
- Editar algo e **mudar o passado**: doses já registradas, histórico de estoque e o PDF do médico
  ficam como estavam.
- Revelar se um e-mail tem conta para quem não deveria saber (recuperar senha, convite).
- Um passo a mais para o idoso no caminho normal: "Tomei" continua com um toque.

## Restrições

- Back-end: Java 21, Spring Boot 3.5, PostgreSQL, Flyway (próxima migração: **V8**). Erros em
  ProblemDetail (`detail`, e `campos` no 400). Acesso negado ao paciente = 404; sem permissão = 403.
- Front: Angular 22 standalone, signals, Reactive Forms, Angular Material, visual da "caixa de
  remédio" (tarjas). Mobile-first, botões de pelo menos 48px.
- Testes: back-end com testes de integração (Testcontainers) no estilo dos `*IT.java` existentes;
  front com Vitest. Tudo verde na CI.
- E-mail é opcional em produção (`app.notificacoes.email.habilitado`). Só a recuperação de senha
  depende dele; o resto funciona sem.

## Abordagens consideradas

**Editar receita**
- (A, escolhida) **Endpoint de edição no back-end** que, numa transação, encerra a receita antiga
  (apagando as doses futuras ainda pendentes) e cria a nova a partir de agora. Atômico, o
  histórico fica intacto, e a tela só chama um endpoint.
- (B) O front chama "encerrar" e depois "criar". Mais simples, mas se a segunda chamada falhar o
  remédio fica sem receita.
- (C) Alterar a receita no lugar e regerar doses. Muda o passado ou exige regras complicadas.

**Convite para quem não tem conta**
- (A, escolhida) **Convite guardado pelo e-mail**: o vínculo fica PENDENTE com o e-mail e sem
  usuário; ao criar conta com esse e-mail, os convites passam para a conta nova. O responsável
  avisa a pessoa por um botão **Mandar no WhatsApp**. Não depende de e-mail configurado.
- (B) Mandar um e-mail de convite com link. Depende de SMTP, que é opcional.
- (C) Manter como está ("peça para a pessoa se cadastrar"). É a lacuna que queremos fechar.

**Recuperar senha**
- (A, escolhida) **Link por e-mail** com token de uso único que vale 1 hora.
- (B) O responsável redefine a senha dos cuidadores. Dá poder demais a uma pessoa sobre a conta
  de outra.

## O que construir

### 1. Minha conta (tela nova, no menu ☰)

- **Meus dados:** mudar nome e e-mail. Mudar o e-mail pede a senha atual; e-mail já usado → 409
  "Este e-mail já tem conta".
- **Trocar a senha:** senha atual + nova (mesmas regras do cadastro).
- **Baixar meus dados:** chama o `GET /api/usuarios/me/dados` que já existe e salva um `.json`.
- **Excluir a conta:** chama o `DELETE /api/usuarios/me` que já existe. A tela explica o que será
  apagado (os pacientes de que a pessoa é responsável, com tudo deles) e pede a senha.
- Ao trocar a senha (aqui ou pelo "Esqueci"), os tokens emitidos antes deixam de valer:
  `usuario.senha_alterada_em`, e o token com `iat` anterior é recusado com 401.

### 2. Esqueci minha senha

- Link "Esqueci minha senha" na tela Entrar → tela pede o e-mail → `POST /api/auth/esqueci-senha`
  responde **sempre 204** (não revela se o e-mail existe).
- Se existe conta ativa: gera um token aleatório, guarda só o **hash** (tabela nova), vale
  **1 hora**, um uso; um pedido novo invalida os anteriores. Manda um e-mail com o link
  `<endereço do front>/redefinir-senha?token=...` (o endereço do front vem de configuração).
- Tela "Nova senha" → `POST /api/auth/redefinir-senha` `{token, senha}`. Token inválido, usado ou
  vencido → 400 "Este link não vale mais. Peça outro."
- Sem e-mail habilitado: o endpoint responde 204 e registra no log que não pôde enviar.

### 3. Editar paciente e excluir paciente

- Na página do paciente, botão **Editar** (para quem pode editar): nome, nascimento, observações.
  `PUT /api/pacientes/{id}`.
- **Excluir paciente**: só o responsável. A tela pede para digitar o nome do paciente.
  `DELETE /api/pacientes/{id}` apaga o paciente com tudo (reaproveitar `excluirComTudo`).

### 4. Editar remédio e aviso de estoque

- Na página do remédio, botão **Editar**: nome, concentração, unidade, instruções.
  `PUT /api/medicamentos/{id}`. Trocar a unidade não converte o estoque (a tela avisa).
- No card do estoque: "Avisar quando faltar **N** dias" usando o `PUT .../estoque/aviso` que já
  existe.

### 5. Editar receita

- Botão **Editar receita** abre o mesmo formulário já preenchido. `PUT /api/posologias/{id}` faz a
  abordagem A. A resposta é a receita nova.
- O formulário de receita ganha **Mais opções** (fechado por padrão): data de início e tolerância
  ("até quanto tempo depois do horário ainda conta como em dia", 5 min a 12 h).

### 6. Remédios parados

- Fim da lista de remédios: "Ver remédios parados (N)" quando N > 0.
- Cada um tem **Voltar a tomar** → `POST /api/medicamentos/{id}/reativar`. As receitas antigas
  continuam encerradas; a tela leva à página do remédio e diz "Cadastre a receita de novo".

### 7. Doses: desfazer e outro horário

- **Desfazer** numa dose TOMADA ou PULADA → `POST /api/doses/{id}/desfazer`: volta a PENDENTE
  (ou PERDIDA, se o prazo já passou, pela regra que já existe) e, se houve baixa de estoque,
  **devolve** a quantidade com uma movimentação nova (o histórico mostra a baixa e a devolução).
  Só até o fim do dia seguinte ao horário da dose, no fuso do paciente; depois → 400. Mesma
  permissão do "Tomei".
- **Tomei em outro horário**: um botão pequeno no card abre a escolha da hora; manda `tomadaEm`
  (a API já aceita). Não aceita horário no futuro.

### 8. Convite para quem não tem conta

- `vinculo_cuidado.usuario_id` passa a aceitar nulo e ganha `email_convidado`. Um convite sem
  conta guarda o e-mail (normalizado). Não pode haver dois convites PENDENTES para o mesmo e-mail
  e paciente.
- No cadastro (`/api/auth/cadastro`), os convites PENDENTES com aquele e-mail passam para a conta
  nova e aparecem em Convites.
- Na aba Pessoas, o convite pendente mostra o e-mail e o botão **Mandar no WhatsApp**
  (`https://wa.me/?text=...` com uma mensagem e o endereço do app).
- O convite para quem já tem conta continua como hoje.

### 9. Agenda de um paciente só

- Na página do paciente, aba **Hoje** (primeira aba) com as doses só dele, usando o
  `GET /api/pacientes/{id}/agenda` que já existe e os mesmos cards da tela Hoje.

## Decisões deixadas para quem constrói

- Nomes de classes, DTOs e componentes, seguindo o estilo do projeto (português, um pacote por
  assunto).
- A ordem das partes, desde que cada parte termine com testes verdes.
- O texto exato das mensagens, no tom das que já existem.

## Decisões minhas (para o Felipe conferir)

- Limite do "Desfazer": até o fim do dia seguinte.
- Tokens antigos deixam de valer quando a senha muda.
- A aba "Hoje" do paciente vem primeiro, antes de Remédios.
- Trocar a unidade do remédio não converte o estoque.
