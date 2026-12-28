# Colocando no ar (Render)

O [Render](https://render.com) tem plano gratuito e lê o arquivo [`render.yaml`](../render.yaml),
que já descreve tudo: um banco PostgreSQL e o app (construído pelo `Dockerfile`).

## Passo a passo

1. Crie uma conta no Render entrando com o GitHub.
2. No painel: **New → Blueprint** e escolha o repositório `controle-medicamentos`.
3. O Render mostra o que vai criar (o banco `medicamentos-db` e o serviço `controle-medicamentos`).
   Clique em **Apply**.
4. Espere o primeiro build (uns 5 a 10 minutos). Quando aparecer **Live**, abra
   `https://<nome-do-app>.onrender.com/swagger-ui.html`.

As chaves `JWT_SEGREDO` e `CRIPTOGRAFIA_CHAVE` são geradas pelo próprio Render. **Nunca troque a
`CRIPTOGRAFIA_CHAVE`** depois de ter dados: as observações dos pacientes ficariam ilegíveis.

## O front (site)

O mesmo Blueprint cria também o site do front, `controle-medicamentos-front`
(um site estático: o Render roda `ng build` e publica os arquivos prontos).

Depois do primeiro deploy, ligue um no outro:

1. **O front precisa saber onde está a API.** Em `frontend/src/environments/environment.prod.ts`,
   `apiUrl` deve ser o endereço do serviço `controle-medicamentos`
   (ex.: `https://controle-medicamentos.onrender.com`, sem barra no final). Se o Render deu outro
   nome, corrija, faça commit e push: o site é reconstruído sozinho.
2. **A API precisa liberar o front (CORS).** No painel do serviço `controle-medicamentos`, em
   **Environment**, preencha `CORS_ORIGENS` com o endereço do site
   (ex.: `https://controle-medicamentos-front.onrender.com`, sem barra no final) e salve.
   Sem isso o navegador bloqueia as chamadas, e no console aparece um erro de "CORS".
   No mesmo lugar, preencha `FRONT_URL` com o **mesmo** endereço do site: ele vai no link do
   e-mail "Esqueci minha senha" (sem ele, o link apontaria para `http://localhost:4200`).
3. Abra o endereço do site, crie uma conta e pronto.

> Lembre: com a API "dormindo" (plano grátis), o primeiro login do dia demora cerca de 1 minuto.

## E-mails de verdade (opcional)

Sem configurar nada, o app funciona, mas não manda e-mail. **Sem e-mail, "Esqueci minha senha"
não funciona** (o link de criar senha nova chega por e-mail) e ninguém recebe lembretes nem
alertas. Para uso de verdade, configure. Para mandar, use um serviço de SMTP
(por exemplo Brevo ou Resend, que têm plano grátis) e preencha no painel do Render, em
**Environment**:

| Variável | Exemplo |
|---|---|
| `EMAIL_HABILITADO` | `true` |
| `MAIL_HOST` | `smtp-relay.brevo.com` |
| `MAIL_PORT` | `587` |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | os dados que o serviço de SMTP te dá |
| `EMAIL_REMETENTE` | `Controle de Medicamentos <avisos@seudominio.com>` |
| `FRONT_URL` | `https://controle-medicamentos-front.onrender.com` (o endereço do site, para o link do e-mail) |

## Aviso no celular (opcional)

O app manda os mesmos avisos do e-mail também como notificação no celular de quem tocar em
**Avisos neste celular** (em Minha conta) ou responder **Sim** no modo tela grande. Para ligar,
gere um par de chaves VAPID uma vez (guarde a privada como senha):

```bash
npx web-push generate-vapid-keys
```

E preencha no painel do Render, em **Environment**:

| Variável | Exemplo |
|---|---|
| `PUSH_HABILITADO` | `true` |
| `VAPID_CHAVE_PUBLICA` | a "Public Key" gerada |
| `VAPID_CHAVE_PRIVADA` | a "Private Key" gerada (nunca no código) |
| `VAPID_ASSUNTO` | `mailto:seu-email@exemplo.com` (o serviço de push usa para falar com você se houver problema) |

Se trocar as chaves, todo mundo precisa ligar os avisos de novo no celular.

No **iPhone**, a notificação só chega com o app instalado na tela inicial (no Safari:
Compartilhar → Adicionar à Tela de Início) e iOS 16.4 ou mais novo. A própria tela explica isso.

## Limites do plano grátis (importante saber)

- **O app "dorme"** depois de 15 minutos sem receber visitas, e demora cerca de 1 minuto para
  acordar. **Dormindo, os jobs não rodam**: sem lembretes (nem por e-mail, nem no celular), sem
  alerta de dose perdida. Para um portfólio isso é aceitável. Para uso real, é preciso um plano
  pago (ou outro provedor).
- **O banco grátis expira** depois de um tempo (veja o prazo atual no site do Render). Para uma
  demonstração, basta recriar.
- Memória pequena (512 MB). O `Dockerfile` já limita o Java a 75% disso.

## Testando a configuração de produção no seu computador

O mesmo jar, sem o perfil `dev`, só com variáveis de ambiente (é o que o Render faz):

```bash
./mvnw -B package -DskipTests
```

```bash
DB_PORT=5432 DATABASE_USERNAME=medicamentos DATABASE_PASSWORD=medicamentos PORT=9090 JWT_SEGREDO=$(openssl rand -base64 32) CRIPTOGRAFIA_CHAVE=$(openssl rand -base64 32) java -jar target/controle-medicamentos-*.jar
```

Depois abra http://localhost:9090/actuator/health/readiness: deve mostrar `{"status":"UP"}`.
