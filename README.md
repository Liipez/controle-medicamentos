# Controle de Medicamentos para Idosos e Cuidadores

![CI](https://github.com/Liipez/controle-medicamentos/actions/workflows/ci.yml/badge.svg)

API para cuidadores (ou o próprio idoso) cadastrarem medicamentos e horários, registrarem cada dose
e avisarem a família quando uma dose é perdida ou o remédio está acabando.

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
| Etapa 1: endpoints de pacientes, medicamentos e posologia | 🚧 |
| Etapa 2: lembretes, alerta ao familiar, estoque | ⏳ |
| Etapa 3: painel de adesão, PDF, múltiplos pacientes | ⏳ |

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

O perfil `dev` traz chaves de desenvolvimento. Em produção, defina:

| Variável | Descrição |
|---|---|
| `DATABASE_URL` | ex.: `jdbc:postgresql://host:5432/medicamentos` |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | credenciais do banco |
| `JWT_SEGREDO` | Base64, ≥ 32 bytes (`openssl rand -base64 32`) |
| `CRIPTOGRAFIA_CHAVE` | Base64, exatamente 32 bytes (`openssl rand -base64 32`) |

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
├── auth/         cadastro, login, emissão de JWT
├── config/         segurança (JWT), agendamento (ShedLock), OpenAPI
├── compartilhado/  base de auditoria, criptografia de campo (AES-GCM), conversores
├── usuario/        Usuario, Consentimento (LGPD)
├── paciente/       Paciente, VinculoCuidado (autorização)
├── medicamento/    Medicamento, Estoque, MovimentacaoEstoque
├── posologia/      Posologia (a regra de horários)
├── dose/           Dose (instâncias concretas + máquina de estados)
└── notificacao/    Notificacao (outbox idempotente)
```

## Decisões técnicas

Detalhes e diagrama ER em [`docs/modelo-de-dados.md`](docs/modelo-de-dados.md).

- **Posologia guarda a regra; dose guarda o instante.** A conversão fica em `CalculadoraHorarios`,
  uma classe pura testada com fusos e horário de verão. Horário local + fuso na regra, `Instant`
  Na dose fica o instante exato. Uso contínuo é resolvido com uma janela deslizante: um job diário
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
