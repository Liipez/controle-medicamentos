# Modelo de dados

PostgreSQL 16, migrations versionadas com Flyway em `src/main/resources/db/migration`.

```mermaid
erDiagram
    USUARIO ||--o{ CONSENTIMENTO : aceita
    USUARIO ||--o{ VINCULO_CUIDADO : "cuida via"
    USUARIO |o--o| PACIENTE : "pode ser (login opcional)"
    PACIENTE ||--o{ VINCULO_CUIDADO : "é cuidado via"
    PACIENTE ||--o{ MEDICAMENTO : usa
    MEDICAMENTO ||--|| ESTOQUE : tem
    ESTOQUE ||--o{ MOVIMENTACAO_ESTOQUE : registra
    MEDICAMENTO ||--o{ POSOLOGIA : "é prescrito por"
    POSOLOGIA ||--o{ POSOLOGIA_HORARIO : "horários fixos"
    POSOLOGIA ||--o{ DOSE : gera
    PACIENTE ||--o{ DOSE : "(desnormalizado)"
    DOSE |o--o| MOVIMENTACAO_ESTOQUE : "baixa"
    DOSE ||--o{ NOTIFICACAO : dispara
    USUARIO ||--o{ NOTIFICACAO : recebe
    PACIENTE ||--o{ EVENTO_PACIENTE : "histórico"
    USUARIO |o--o{ EVENTO_PACIENTE : "fez"
    USUARIO ||--o{ REDEFINICAO_SENHA : "pede"
    USUARIO ||--o{ INSCRICAO_PUSH : "avisos no celular"

    USUARIO { uuid id PK
              string email UK
              string senha_hash
              string telegram_chat_id
              string fuso_horario }
    PACIENTE { uuid id PK
               uuid usuario_id FK "nullable, unique"
               string nome
               bytea observacoes_cifradas }
    VINCULO_CUIDADO { uuid id PK
                      uuid usuario_id FK
                      uuid paciente_id FK
                      string papel "RESPONSAVEL|CUIDADOR|FAMILIAR|PROPRIO_PACIENTE"
                      string status "PENDENTE|ATIVO|REVOGADO"
                      bool pode_editar
                      bool pode_registrar_dose
                      bool recebe_alertas }
    MEDICAMENTO { uuid id PK
                  uuid paciente_id FK
                  string nome
                  string unidade }
    ESTOQUE { uuid medicamento_id PK
              numeric quantidade
              int dias_para_aviso }
    POSOLOGIA { uuid id PK
                string tipo "INTERVALO|HORARIOS_FIXOS"
                numeric quantidade_por_dose
                int intervalo_horas
                time horario_inicio
                date data_inicio
                date data_fim "null = contínuo"
                string fuso_horario
                int tolerancia_minutos
                timestamptz doses_geradas_ate }
    DOSE { uuid id PK
           uuid posologia_id FK
           uuid paciente_id FK
           timestamptz agendada_para
           string status "PENDENTE|TOMADA|PULADA|PERDIDA" }
    REDEFINICAO_SENHA { uuid id PK
                        uuid usuario_id FK
                        string token_hash UK
                        timestamptz expira_em
                        timestamptz usado_em "null = ainda não usado" }
    INSCRICAO_PUSH { uuid id PK
                     uuid usuario_id FK
                     string endpoint UK
                     string p256dh
                     string auth }
    EVENTO_PACIENTE { uuid id PK
                      uuid paciente_id FK
                      string tipo "DOSE_TOMADA|ESTOQUE_ENTRADA|RECEITA_MUDOU|..."
                      timestamptz quando
                      uuid autor_id FK "nullable (conta apagada ou sistema)"
                      string medicamento "nome na hora do evento"
                      numeric quantidade
                      string texto
                      uuid origem_id "só na cópia do passado" }
    NOTIFICACAO { uuid id PK
                  string chave_idempotencia UK
                  string tipo
                  string canal
                  string status }
```

## Migrations

| Versão | Conteúdo |
|---|---|
| V1 | `usuario`, `consentimento` |
| V2 | `paciente`, `vinculo_cuidado` |
| V3 | `medicamento`, `estoque`, `movimentacao_estoque` |
| V4 | `posologia`, `posologia_horario` |
| V5 | `dose` + FK de `movimentacao_estoque.dose_id` |
| V6 | `notificacao` (outbox com idempotência) |
| V7 | `shedlock` |
| V8 | desfazer dose (estorno no estoque) |
| V9 | minha conta (tokens anteriores à troca de senha deixam de valer) |
| V10 | `redefinicao_senha` (Esqueci minha senha) |
| V11 | convite para quem ainda não tem conta |
| V12 | um só "próprio paciente" por paciente |
| V13 | `inscricao_push` (aviso no celular) |
| V14 | `evento_paciente` (histórico: quem fez o quê) |
| V15 | migration Java: copia para o histórico o que já tinha acontecido (doses, estoque, remédios e receitas), sem duplicar (`UNIQUE (tipo, origem_id)`) |

## Decisões

**Paciente separado de Usuario.** O idoso pode não ter login. `paciente.usuario_id` é opcional e único.

**Autorização pelo vínculo.** Toda leitura de dados de paciente passa por `vinculo_cuidado` com `status = 'ATIVO'`. As permissões são booleanos explícitos, e um índice parcial garante no máximo um `RESPONSAVEL` ativo por paciente. Os IDs são UUID para não expor sequências na API.

**Posologia guarda a regra, dose guarda o instante.** A posologia armazena horário local (`TIME`) + `fuso_horario`. A dose armazena `TIMESTAMPTZ` (`Instant` no Java), calculado com `ZonedDateTime`. Assim, "8h" continua sendo 8h no relógio do paciente.

**Janela deslizante.** Uso contínuo (`data_fim` nula) não pode gerar todas as doses de uma vez. Um job diário gera os próximos N dias e avança `doses_geradas_ate`.

**Idempotência em três pontos, todos garantidos pelo banco:**

| Risco | Proteção |
|---|---|
| Job de geração roda duas vezes | `UNIQUE (posologia_id, agendada_para)` + `ON CONFLICT DO NOTHING` |
| Duplo clique em "tomei" dá baixa dupla no estoque | índice único parcial em `movimentacao_estoque(dose_id) WHERE tipo = 'BAIXA_DOSE'` |
| Lembrete reenviado após falha ou restart | `UNIQUE (chave_idempotencia)`: insere antes de enviar e só envia se inseriu |
| Duas instâncias rodando o mesmo job | ShedLock (tabela `shedlock`) |
| Cópia do histórico rodar de novo | índice único parcial `evento_paciente(tipo, origem_id)` + `ON CONFLICT DO NOTHING` |

**Concorrência.** `dose.versao` e `estoque.versao` servem para `@Version`. Assim, o usuário marcando "tomei" e o job marcando "perdida" ao mesmo tempo não se sobrescrevem.

**Status PERDIDA.** Só o job atribui esse status, depois de `tolerancia_minutos`. O usuário pode corrigir depois (PERDIDA → TOMADA) se tomou atrasado. `tomada_em` (quando tomou) é diferente de `registrada_em` (quando marcou no app).

**LGPD.**
- `consentimento` guarda a versão do termo aceito e a revogação.
- Observações clínicas ficam em `BYTEA`, cifradas na aplicação com AES-GCM via `AttributeConverter`.
- `DELETE FROM paciente` apaga em cascata medicamentos, estoque, posologias, doses, notificações e vínculos. Isso foi testado.

**Estoque.** O saldo fica materializado em `estoque.quantidade` (com `CHECK >= 0`), e o histórico completo em `movimentacao_estoque`. Os dias restantes são calculados como `quantidade / (quantidade_por_dose × doses por dia)`, somando as posologias ativas.

## Mapeamento JPA (dicas)

- `@Enumerated(EnumType.STRING)` em todos os enums: os CHECKs do banco usam os nomes.
- `spring.jpa.hibernate.ddl-auto=validate`: o Flyway cria o schema, e o Hibernate só confere.
- `spring.jpa.properties.hibernate.jdbc.time_zone=UTC`.
- `ShedLock`: `new JdbcTemplateLockProvider(Configuration.builder().withJdbcTemplate(jdbc).usingDbTime().build())`.
