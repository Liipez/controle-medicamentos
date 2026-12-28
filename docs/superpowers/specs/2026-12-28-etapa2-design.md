# Etapa 2: o próprio paciente no celular dele, modo tela grande e notificação

## Por quê

O app vai ser usado de verdade. A dose esquecida é o problema principal, e ela acontece
justamente quando ninguém da família está perto: o idoso que mora sozinho. Hoje só quem cuida
tem conta e os avisos saem só por e-mail, que o idoso não abre.

Dois públicos novos:

1. **O idoso no celular dele**, com a família acompanhando de longe.
2. **Quem cuida dos próprios remédios** (qualquer idade), sem idoso nem família.

## Objetivos

- O próprio paciente tem conta e usa o app no celular dele.
- Quem cria a conta pode dizer "é para mim" e vira o próprio paciente na hora.
- O próprio paciente cai no **modo tela grande**: a próxima dose e um "Tomei" enorme.
- **Notificação no celular** na hora da dose (e nos alertas que hoje só vão por e-mail).
- O app é **instalável** (ícone na tela inicial), o que no iPhone é obrigatório para receber
  notificação.

## Não é desta etapa

- **Código de pareamento** (ligar o celular do idoso com 6 dígitos, sem e-mail e senha):
  escolhido para depois (opção C). Vai para `docs/ideias.md`.
- Botões "Tomei" dentro da própria notificação (ela abre o app, e o Tomei está a um toque).
- Configurar o Render (fica para quando formos mexer nele). Lembrete: no plano grátis a API
  dorme e as notificações não saem.
- Foto do remédio (ideia 3).

## O que não pode acontecer

- O idoso apagar ou mudar remédio sem querer: o próprio paciente convidado **não edita** por
  padrão (a família pode ligar a permissão).
- Notificação repetida: o despacho já é idempotente por dose, pessoa e canal; o canal novo
  entra nesse mesmo esquema.
- Notificar mais do que hoje: os mesmos avisos do e-mail (lembrete, dose perdida, estoque
  acabando), só que por um canal a mais.
- Chave privada de notificação no repositório (fica em variável de ambiente; a de
  desenvolvimento só no perfil `dev`, como o segredo do JWT).

## Restrições

- As mesmas da Etapa 1: migrações novas a partir de **V12**, erros 422/409/403/404 como hoje,
  textos curtos em português, botões de pelo menos 48px, campos `outline`, testes antes do código.
- iPhone: notificação de site só com o app instalado na tela inicial e iOS 16.4 ou mais novo.
- O banco já prevê isto: `paciente.usuario_id` (único) aponta para a conta do próprio paciente,
  o papel `PROPRIO_PACIENTE` existe e a tabela `notificacao` já aceita o canal `PUSH`.

## Abordagens consideradas

- **A) Conta normal com convite** (escolhida para agora): reaproveita convite (inclusive
  sem conta + WhatsApp), permissões, sair e LGPD. Custo: alguém digita e-mail e senha uma vez
  no celular do idoso.
- **B) Código de pareamento**: mais fácil para o idoso, mas é um tipo de login novo que exige
  mais cuidado (código roubado, aparelho perdido, desligar à distância).
- **C) As duas, A agora e B depois**: escolhida pelo Felipe.

## Como fica

### 1. "É para mim"

- No cadastro de paciente (tela Pacientes) aparece a escolha **"De quem são os remédios?"**:
  *de outra pessoa* / *meus*. Com *meus*, o nome vem preenchido com o nome da conta.
- O paciente criado aponta para a minha conta (`paciente.usuario_id`) e eu continuo
  **responsável** (posso tudo). Uma conta só pode ser o próprio paciente de **um** paciente;
  a opção some se já for (409 se a API receber de novo).
- Conta nova, sem paciente nenhum: a tela Hoje vazia oferece dois botões,
  **"Cuidar dos meus remédios"** e **"Cuidar de outra pessoa"**.

### 2. Dar acesso ao próprio paciente

- Na aba Pessoas, o responsável vê **"O próprio paciente usa o app?"** com o botão
  **"Dar acesso a ele"**: pede só o e-mail (vale e-mail sem conta, com "Mandar no WhatsApp").
- O convite tem papel `PROPRIO_PACIENTE` e permissões padrão: marca Tomei/Pulei **sim**,
  muda remédios **não**, recebe alertas da família **não**. Recebe os lembretes do horário
  (porque marca dose).
- Ao aceitar, o paciente passa a apontar para essa conta. Só um por paciente: com um já
  ligado ou convidado, o botão some (409 na API). Se ele sair ou for removido, a ligação
  `paciente.usuario_id` é desfeita.
- A resposta do paciente ganha **`souEu`** (o paciente é a minha conta).

### 3. Modo tela grande

- Rota **`/tela-grande`**. Quem só é próprio paciente (nenhum outro vínculo) cai nela depois
  de entrar e ao abrir o app. Quem é "é para mim" e responsável cai no app normal, com um botão
  **"Modo tela grande"** no Hoje.
- Mostra a **próxima dose pendente de hoje** (atrasadas primeiro):
  - nome do remédio e concentração em letra bem grande, horário, "1 comprimido", instruções;
  - **"Tomei"** ocupando boa parte da tela; **"Pulei"** pequeno embaixo (pede o motivo, como hoje);
  - depois do Tomei: "Tomada às 08:05" com **Desfazer** e, embaixo, "Próxima: Metformina às 20:00";
  - sem dose pendente: **"Tudo certo por hoje"** e a próxima de amanhã, se houver.
- Atualiza sozinha a cada minuto e quando o app volta para a frente.
- Pequeno link **"Ver o dia todo"** (o Hoje normal) e o menu de sempre (Minha conta, Sair).
  Sem trava de tela: o celular é dele.
- Pede uma vez **"Receber aviso na hora do remédio?"** (ativa a notificação, ver 4).

### 4. Notificação no celular (Web Push)

- O app vira instalável: manifesto, ícones e service worker do Angular.
- Em **Minha conta**: **"Avisos neste celular"** com ligar/desligar. No iPhone sem o app
  instalado, em vez do botão aparece como instalar ("Compartilhar → Adicionar à Tela de Início").
  Sem suporte no navegador: "Este navegador não recebe avisos".
- API:
  - `GET /api/push/chave-publica` (pública), `POST /api/push/inscricoes` (guarda endpoint e
    chaves do aparelho, ligado à conta), `DELETE /api/push/inscricoes` (pelo endpoint).
  - Tabela nova de inscrições (uma conta pode ter vários aparelhos; o mesmo endpoint não
    repete).
  - Canal novo **`PUSH`**: um enviador a mais na interface que já existe. Alcança quem tem
    inscrição. Manda para todos os aparelhos da pessoa; aparelho que o serviço de push diz que
    não existe mais (404/410) é apagado.
  - Chaves VAPID por variável de ambiente; sem elas o canal fica desligado (como o e-mail).
- A notificação mostra o mesmo título e texto do e-mail e, ao tocar, abre o app: o próprio
  paciente vai para `/tela-grande`, os outros para `/hoje`.
- Excluir a conta apaga as inscrições.

## Fica a critério de quem implementar

- Biblioteca de Web Push no Java (ou implementação própria do VAPID).
- Ícones do app (simples, na identidade "caixa de remédio").
- Como mandar o endereço de destino junto da notificação sem quebrar a interface
  `EnviadorNotificacao` (por exemplo, o enviador decide pelo papel do destinatário).
- Tamanhos exatos de letra do modo tela grande, desde que o nome do remédio seja lido de longe
  num celular de 390px.
