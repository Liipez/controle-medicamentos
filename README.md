# Controle de Medicamentos para Idosos e Cuidadores

![CI](https://github.com/Liipez/controle-medicamentos/actions/workflows/ci.yml/badge.svg)

API (Spring Boot) e app web instalável (Angular) para cuidadores, ou o próprio idoso, cadastrarem
medicamentos e horários, registrarem cada dose e avisarem a família quando uma dose é perdida ou o
remédio está acabando.

> ⚠️ **Este app não fornece orientação médica.** Ele apenas organiza o que foi prescrito pelo médico.

## O problema

<!-- TODO: conte a motivação real: quem você viu passar por isso, o que dava errado. -->

## Status

| Etapa | Situação |
|---|---|
| Modelo de dados + migrations | ✅ |
| Esqueleto (segurança JWT, ShedLock, OpenAPI, Docker, CI) | ✅ |
| Geração de doses (posologia → horários, janela deslizante, job diário) | ✅ |
| Cadastro e login (JWT, consentimento LGPD, erros RFC 9457) | ✅ |
| Avisos por e-mail (outbox com reenvio, Mailpit no ambiente local) | ✅ |
| Lembrete no horário da dose | ✅ |
| Dose não confirmada → alerta ao familiar | ✅ |
| Aviso de estoque acabando | ✅ |
| Cadastro da receita (posologia) | ✅ |
| Relatório de adesão em PDF | ✅ |
| LGPD: baixar meus dados e apagar conta | ✅ |
| Deploy (Render) | ✅ pronto, veja [`docs/deploy.md`](docs/deploy.md) |
| Pacientes | ✅ |
| Remédios e entrada de estoque | ✅ |
| Agenda do dia + marcar tomei/pulei | ✅ |
| Convidar familiar | ✅ |
| Painel de adesão | ✅ |
| Corrigir e desfazer (editar paciente, remédio e receita, desfazer dose, remédios parados) | ✅ |
| Minha conta, Esqueci minha senha, convite para quem ainda não tem conta | ✅ |
| O próprio paciente no celular dele ("é para mim" e convite), modo tela grande | ✅ |
| App instalável (PWA) e aviso no celular (Web Push) | ✅ |
| Histórico (quem fez o quê), calendário do mês e lista de compras com WhatsApp | ✅ |

## Front-end (Angular)

As telas ficam em [`frontend/`](frontend/): Angular 22 + Angular Material, pensadas primeiro para o celular.
Design: [`docs/superpowers/specs/2026-12-21-frontend-angular-design.md`](docs/superpowers/specs/2026-12-21-frontend-angular-design.md).

Com o back-end rodando (veja "Rodando localmente"):

```bash
cd frontend
```

```bash
npm install
```

```bash
npx ng serve
```

Abra http://localhost:4200. O `ng serve` repassa as chamadas `/api` para a porta 8080 (`proxy.conf.json`).

| Tela | O que faz |
|---|---|
| Entrar / Criar conta | Login e cadastro com os consentimentos da LGPD |
| Esqueci minha senha / Senha nova | Link por e-mail que vale 1 hora e uma vez só |
| Início | Quem só é o próprio paciente abre direto no **modo tela grande**; os outros, no Hoje |
| Modo tela grande | Só a próxima dose, em letra grande, com um **Tomei** enorme, Desfazer e "Próxima: ..."; pergunta uma vez se quer aviso no celular |
| Hoje | Doses do dia de todos os pacientes, Tomei / Pulei, **Tomei em outro horário**, **Desfazer**, navegação entre dias, aviso de convite; sem paciente, **Cuidar dos meus remédios** ou **de outra pessoa** |
| Pacientes | Lista e cadastro de pacientes, com **De quem são os remédios?** (de outra pessoa / meus) |
| Paciente | **Editar** e **Excluir paciente** (só o responsável, digitando o nome) |
| Paciente → Hoje | As doses do dia só deste paciente, com os mesmos botões |
| Paciente → Remédios | Remédios com estoque, "dias restantes", selo **Acabando**, cadastro, **Comprei mais** e **remédios parados** (Voltar a tomar) |
| Remédio | **Editar**, estoque com histórico, **Corrigir quantidade**, **quando avisar que está acabando**, receitas (horários certos ou de X em X horas, **Mais opções**: início e tolerância), **Editar receita**, encerrar receita, **Parou de tomar** |
| Paciente → Painel | Adesão em % (7 ou 30 dias), gráfico dia a dia, adesão por remédio, o que está acabando e **PDF para o médico** |
| Paciente → Painel → Calendário do mês | Cada dia pintado pela adesão (verde 90% ou mais, amarelo 60% a 89%, vermelho menos de 60%, cinza sem dose); tocar num dia mostra as doses dele |
| Paciente → Histórico | Tudo o que aconteceu, quem fez e quando ("Ana marcou Tomei…", "Felipe comprou 30 comprimidos…"), agrupado por dia, com **Ver mais** |
| Paciente → Pessoas | Quem cuida, convidar por e-mail (mesmo quem ainda não tem conta, com **Mandar no WhatsApp**), **Dar acesso ao próprio paciente**, permissões (marcar dose, editar, receber alertas), remover / sair |
| Compras | O que acaba nesta semana, de todos os pacientes, quanto comprar para 30 dias, **Comprei** e **Mandar no WhatsApp**; o menu mostra quantos remédios faltam |
| Convites | Convites recebidos, Aceitar / Recusar |
| Minha conta | Mudar nome e e-mail, trocar a senha (desconecta os outros aparelhos), **Avisos neste celular**, **Baixar meus dados**, **Excluir a conta** |

Testes do front: `npx ng test --watch=false` (Vitest).

## Stack

Java 21 · Spring Boot 3.5 · Spring Security (JWT) · Spring Data JPA · PostgreSQL 16 · Flyway ·
ShedLock · springdoc-openapi · JUnit 5 + Testcontainers · JaCoCo · Docker · GitHub Actions

## Rodando localmente

Requisitos: JDK 21 e Docker.

```bash
docker compose up -d
```

```bash
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
```

- Swagger: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health
- E-mails enviados pelo app (Mailpit): http://localhost:8025

O perfil `dev` traz chaves de desenvolvimento. Em produção, defina:

| Variável | Descrição |
|---|---|
| `DATABASE_URL` | ex.: `jdbc:postgresql://host:5432/medicamentos` (ou `DB_HOST`, `DB_PORT`, `DB_NAME`) |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | credenciais do banco |
| `JWT_SEGREDO` | Base64, ≥ 32 bytes (`openssl rand -base64 32`) |
| `CRIPTOGRAFIA_CHAVE` | Base64, exatamente 32 bytes (`openssl rand -base64 32`) |
| `PORT` | porta HTTP (padrão 8080) |
| `EMAIL_HABILITADO`, `MAIL_*`, `EMAIL_REMETENTE` | envio de e-mail (opcional, veja [`docs/deploy.md`](docs/deploy.md)); sem ele não há "Esqueci minha senha" |
| `FRONT_URL` | endereço do site, usado no link do e-mail "Esqueci minha senha" (padrão `http://localhost:4200`) |
| `PUSH_HABILITADO`, `VAPID_CHAVE_PUBLICA`, `VAPID_CHAVE_PRIVADA`, `VAPID_ASSUNTO` | aviso no celular (opcional, veja [`docs/deploy.md`](docs/deploy.md)) |

## Testes

```bash
./mvnw verify
```

- `*Test`: unitários, sem Spring nem banco (regras de domínio).
- `*IT`: integração com PostgreSQL real via Testcontainers. Subir o contexto já prova que as
  migrations aplicam e que todas as entidades batem com o schema (`ddl-auto=validate`).

Cobertura: `target/site/jacoco/index.html`.

## Estrutura

Pacotes por funcionalidade, não por camada:

```
br.com.controlemedicamentos
├── auth/           cadastro, login, emissão de JWT
├── config/         segurança (JWT), agendamento (ShedLock), OpenAPI
├── compartilhado/  base de auditoria, criptografia de campo (AES-GCM), conversores
├── usuario/        Usuario, Consentimento (LGPD)
├── paciente/       Paciente, VinculoCuidado (autorização), convites
├── medicamento/    Medicamento, Estoque, MovimentacaoEstoque
├── posologia/      Posologia (a regra de horários)
├── dose/           Dose (máquina de estados), agenda do dia, tomei/pulei
├── notificacao/    Notificacao (outbox idempotente), envio por e-mail
├── aviso/          jobs: lembrete, dose perdida, estoque baixo
├── relatorio/      relatório de adesão em PDF, painel
└── privacidade/    LGPD: exportar dados, apagar conta
```

## Decisões técnicas

Detalhes e diagrama ER em [`docs/modelo-de-dados.md`](docs/modelo-de-dados.md).

- **Posologia guarda a regra; dose guarda o instante.** A conversão fica em `CalculadoraHorarios`,
  uma classe pura testada com fusos e horário de verão. A regra guarda horário local + fuso; na dose fica o
  instante exato (`Instant`). Uso contínuo é resolvido com uma janela deslizante: um job diário
  mantém as doses criadas até 7 dias à frente, continuando de onde parou.
- **Idempotência garantida pelo banco**, não só pelo código: gerar doses, dar baixa no estoque e
  enviar lembretes usam chaves únicas + `INSERT ... ON CONFLICT DO NOTHING`. O ShedLock evita que
  duas instâncias rodem o mesmo job.
- **Autorização por vínculo:** um usuário só acessa um paciente com `VinculoCuidado` ativo, e as
  permissões são explícitas. IDs são UUID.
- **LGPD:** consentimento versionado, observações clínicas cifradas com AES-256-GCM e exclusão do
  paciente em cascata.
- **Login sem vazar informação:** a mesma mensagem e o mesmo tempo de resposta para e-mail
  inexistente e senha errada, então não dá pra descobrir quem tem conta. O token só carrega o ID.
- **Lock otimista** (`@Version`) em dose e estoque: o usuário e o job não se sobrescrevem.
- **Avisos com outbox:** o aviso é primeiro gravado no banco (com chave única, então nunca sai
  repetido) e um job envia depois, tentando de novo até 5 vezes se o e-mail falhar. Se o servidor
  de e-mail cair, nada se perde.
- **Um "porteiro" para os dados do paciente** (`AcessoPacienteService`): toda rota passa por ele.
  Sem vínculo, a resposta é 404 (o paciente "não existe" para você); com vínculo, mas sem a
  permissão, a resposta é 403.
- **Aviso no celular sem biblioteca externa:** a cifra do Web Push (RFC 8291) e a assinatura
  VAPID (RFC 8292) usam só o Java, conferidas byte a byte com o exemplo da própria RFC. É mais um
  canal no mesmo outbox do e-mail. O servidor só aceita endereços dos serviços de push dos
  navegadores (Google, Mozilla, Apple, Microsoft), para não poder ser usado para chamar endereços
  internos.
- **Datas no fuso do paciente:** o banco guarda tudo em UTC, mas lembretes, PDF e respostas
  mostram o horário de onde o idoso mora.
