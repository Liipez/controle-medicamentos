# Roteiro de estudo

Para quem já fez um CRUD simples com Spring. A ideia é **entender o que já existe** antes de
escrever código novo.

Para cada etapa: leia os arquivos, responda às perguntas **com suas palavras** (num caderno ou
num arquivo seu) e só depois passe para a próxima. Se travar numa pergunta, tudo bem: anote e
pergunte.

---

## Etapa 0: rodar o app (30 min)

```bash
docker compose up -d
```

```bash
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
```

Abra http://localhost:8080/swagger-ui.html e faça, pelo Swagger:
1. `POST /api/auth/cadastro` com seus dados
2. Copie o `accessToken` da resposta
3. Clique em **Authorize** (cadeado no topo), cole o token
4. `GET /api/usuarios/me`

Depois tente: senha com 3 caracteres, e-mail repetido, `aceitouTermosDeUso: false`.
Veja o que volta em cada caso.

---

## Etapa 1: o banco nasce de arquivos SQL (Flyway)

**Novidade em relação ao seu CRUD:** no CRUD simples, o Hibernate costuma criar as tabelas
sozinho (`ddl-auto=update`). Aqui, **quem cria as tabelas são arquivos SQL versionados**, e o
Hibernate só confere se as entidades batem com elas (`ddl-auto=validate`).

Leia:
- `src/main/resources/db/migration/V1__usuarios_e_consentimento.sql`
- `src/main/resources/db/migration/V2__pacientes_e_vinculos.sql`
- `src/main/resources/application.yml` (procure `ddl-auto`)

Perguntas:
1. Por que é perigoso deixar o Hibernate criar/alterar tabelas sozinho em produção?
2. O que aconteceria se você editasse o arquivo `V1` depois que ele já rodou no banco? (Dica: pesquise "flyway checksum")
3. Se você precisar adicionar uma coluna `telefone` em `paciente`, onde faria isso?
4. Por que `paciente.usuario_id` pode ser nulo?

---

## Etapa 2: entidades sem setters

**Novidade:** no CRUD simples, a entidade costuma ter `getX()` e `setX()` para tudo. Aqui
**não há setters**: a entidade só muda através de métodos com nome de negócio.

Leia:
- `usuario/Usuario.java`
- `dose/Dose.java` (o mais importante)
- `dose/DoseTest.java`

Perguntas:
1. Em `Dose`, por que não existe `setStatus(...)`? O que poderia dar errado se existisse?
2. O que acontece se alguém chamar `marcarPulada` numa dose que já está `TOMADA`?
3. Para que serve o construtor `protected Usuario() {}` vazio?
4. `DoseTest` não sobe Spring nem banco. Por que isso é bom?

---

## Etapa 3: o caminho de uma requisição (cadastro)

Siga o cadastro **na ordem em que ele acontece**:

1. `auth/CadastroRequest.java`: o JSON que chega
2. `auth/AuthController.java`: recebe a requisição
3. `auth/AuthService.java`: as regras
4. `auth/TokenService.java`: gera o token
5. `compartilhado/TratadorDeErros.java`: transforma exceções em respostas de erro

Perguntas:
1. `CadastroRequest` é um `record`. O que é um record e por que serve bem para isso?
2. Onde é validado que a senha tem pelo menos 8 caracteres? Quem dispara essa validação?
3. Em `AuthService.cadastrar`, por que existe o `try/catch` de `DataIntegrityViolationException` se já tem o `existsByEmail` antes?
4. Em `AuthService.autenticar`, para que serve o `hashFalso`?
5. Quando o service lança `EmailJaCadastradoException`, como isso vira um HTTP 409?

---

## Etapa 4: como o token é conferido

Leia:
- `config/SegurancaConfig.java`
- `usuario/UsuarioController.java`
- `compartilhado/UsuarioLogado.java`

Perguntas:
1. Quais rotas funcionam sem token?
2. O que vai dentro do token? Cole um token seu em https://jwt.io e veja.
3. Qualquer pessoa consegue ler o conteúdo do token. Então o que impede alguém de trocar o ID que está nele?
4. Em `UsuarioController.eu(...)`, de onde vem o parâmetro `Jwt jwt`?

---

## Etapa 5: testes com banco de verdade

**Novidade:** em vez de H2 (banco falso em memória), os testes sobem um **PostgreSQL de
verdade** num container Docker (Testcontainers).

Leia:
- `src/test/java/.../TestcontainersConfig.java`
- `src/test/java/.../IntegracaoTest.java`
- `src/test/java/.../auth/AuthIT.java`

Rode:

```bash
./mvnw verify
```

Perguntas:
1. Por que testar com o mesmo banco de produção, e não com H2?
2. Qual a diferença entre um arquivo `*Test.java` e um `*IT.java` neste projeto?
3. Os testes de `AuthIT` cadastram o mesmo e-mail várias vezes e não dá conflito. Por quê? (Dica: `@Transactional` em teste)
4. **Quebre algo de propósito:** mude a mensagem de erro em `CredenciaisInvalidasException` e rode os testes. Qual falha? Desfaça.

---

## Missão 1: cadastro de paciente

Quando terminar o roteiro, você vai escrever sua primeira funcionalidade. Veja a descrição em
[missao-1-pacientes.md](missao-1-pacientes.md).
