# Missão 1: cadastro de paciente

**Objetivo:** o cuidador logado consegue cadastrar um paciente e listar os pacientes dele.
Ele **não pode** ver pacientes de outros cuidadores.

## O que construir

### `POST /api/pacientes`
Cria um paciente. Quem cadastra vira automaticamente o **responsável** por ele.

Requisição:
```json
{
  "nome": "Maria da Silva",
  "dataNascimento": "1945-03-10",
  "observacoes": "Hipertensa. Alergia a dipirona."
}
```

Resposta: **201 Created**, com o paciente criado (id, nome, dataNascimento, observacoes).

Regras:
- `nome` é obrigatório, com no máximo 120 caracteres
- `dataNascimento` é opcional, mas não pode ser no futuro
- `observacoes` é opcional, com no máximo 1000 caracteres

### `GET /api/pacientes`
Lista **só** os pacientes que o usuário logado pode ver.

### `GET /api/pacientes/{id}`
Detalhe de um paciente. Se o usuário não tiver vínculo com ele: **404**. Não use 403: o 403
revelaria que aquele paciente existe.

## Peças que já existem (use-as!)
| Peça | Onde |
|---|---|
| Entidade `Paciente` | `paciente/Paciente.java` |
| Criar o vínculo de responsável | `VinculoCuidado.responsavel(...)` |
| Buscar pacientes visíveis | `PacienteRepository.findVisiveisPor(...)` |
| Checar se tem vínculo (já devolve 404) | `AcessoPacienteService.exigirAcesso(usuarioId, pacienteId)` |
| ID de quem está logado | `UsuarioLogado.id(jwt)` |
| Exemplo de controller + service + DTO | pacote `posologia/` (o mais parecido com o seu) |
| Exemplo de teste de API | `posologia/PosologiaApiIT.java` |
| Montar dados de teste rápido | `Cenario` (em `src/test`) |

## O que você vai criar
Sugestão, todos no pacote `paciente/`:
- `PacienteRequest` (record com validações)
- `PacienteResponse` (record)
- `PacienteService`
- `PacienteController`
- `PacienteIT` (testes)

## Pronto quando
- [ ] Cadastrar um paciente pelo Swagger funciona e retorna 201
- [ ] O paciente aparece no `GET /api/pacientes`
- [ ] Outro usuário (faça um segundo cadastro) **não** vê esse paciente na lista
- [ ] Outro usuário recebe **404** no `GET /api/pacientes/{id}` desse paciente
- [ ] Nome vazio retorna 400 dizendo qual campo está errado
- [ ] Sem token retorna 401
- [ ] Existe um teste automático para cada item acima, e `./mvnw verify` passa

## Dicas (leia só se travar)

<details>
<summary>Dica 1: onde salvar o vínculo?</summary>

No service, na mesma transação (`@Transactional`) em que salva o paciente. Se salvar o
paciente e falhar ao salvar o vínculo, o paciente fica "órfão", sem ninguém que consiga vê-lo.
</details>

<details>
<summary>Dica 2: como pegar o usuário logado no service?</summary>

O controller recebe `@AuthenticationPrincipal Jwt jwt` e passa `UsuarioLogado.id(jwt)` para o
service. Para criar o vínculo você precisa da entidade `Usuario`: veja
`UsuarioRepository.getReferenceById(...)`.
</details>

<details>
<summary>Dica 3: data no futuro</summary>

Existe uma anotação do Bean Validation para isso. Procure por `@Past` e `@PastOrPresent`.
</details>

<details>
<summary>Dica 4: no teste, como ter dois usuários?</summary>

Em `AuthIT` tem um método `cadastrar(...)` que devolve o token. Faça algo parecido: cadastre
dois usuários, guarde os dois tokens e use um para cada requisição.
</details>

## Quando terminar
Me manda o código (ou o link do commit) que eu reviso como numa revisão de pull request de
verdade.
