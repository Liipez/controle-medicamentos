# Etapa 3: histórico, calendário do mês e lista de compras

## Por quê

Quem cuida de um idoso raramente está sozinho: filha, neto, cuidadora e o próprio idoso mexem
no mesmo cadastro. Hoje o app mostra o estado atual (a dose de hoje, o estoque, a adesão dos
últimos dias), mas não responde três perguntas que a família faz o tempo todo:

- **"Quem deu o remédio? Alguém mexeu na receita?"** — para confiar no que aconteceu e não dar
  a mesma dose duas vezes. → **Histórico** (ideia 4 de `docs/ideias.md`).
- **"Como foi o mês?"** — para ver de relance os dias ruins e contar ao médico. → **Calendário
  do mês** (ideia 5).
- **"O que preciso comprar?"** — sem abrir remédio por remédio de cada paciente. → **Lista de
  compras** (ideia 6).

## Objetivos

- Histórico por paciente: quem fez o quê e quando, do mais recente para o mais antigo. Nasce
  com o passado que o banco já tem (doses marcadas, compras, ajustes, remédios e receitas
  cadastrados) e, daqui em diante, registra **tudo**, inclusive o que hoje se perde: desfazer,
  mudança de receita, remédio editado, pessoas que entram e saem.
- Calendário do mês no Painel, cada dia pintado pela adesão; tocar no dia mostra as doses dele.
- Tela "Compras" com todos os pacientes da pessoa, o que acaba em até 7 dias, quanto comprar
  para 30 dias, botão "Mandar no WhatsApp" e "Comprei" em cada remédio.

## Não é desta etapa

- Filtros ou busca no histórico; exportar o histórico em PDF.
- Desfazer/editar a partir do histórico (ele só mostra).
- Lista de compras por caixa ou com preço/farmácia; mandar a lista sozinho (agendado).
- Calendário de meses futuros; o calendário dentro do PDF do médico.
- A demonstração (ideia 10) — é a etapa seguinte.

## O que não pode acontecer

- **Histórico mentindo.** Um "Tomei" desfeito não pode continuar aparecendo como tomado sem o
  "desfez" logo acima; um evento nunca some porque o remédio foi renomeado ou parado.
- **Dado de saúde vazando.** O histórico só aparece para quem tem vínculo ativo com o
  paciente, com o mesmo "porteiro" das outras rotas (sem vínculo: 404). As observações do
  paciente (cifradas) nunca são copiadas para o histórico; o motivo do "Pulei" pode aparecer,
  porque essas mesmas pessoas já o veem na agenda.
- **Histórico duplicado.** O passado é copiado uma vez só; uma ação nova gera um evento só.
- **Calendário que acusa sem motivo.** Dia sem dose, dia futuro e o que ainda não venceu hoje
  não podem aparecer vermelhos.
- **Lista de compras com quem não pode comprar.** "Comprei" só aparece para quem pode editar
  aquele remédio (a mesma regra do "Comprei mais" de hoje).

## Restrições

- Mesma pilha: Spring Boot 3.5, Flyway (próxima migration é a V14), Angular 22 standalone,
  Material, Vitest; testes de integração com Testcontainers.
- Fuso do paciente em tudo que é "dia" (calendário, agrupamento do histórico), como no Painel.
- Tela de celular de 390px primeiro; textos em português simples, como o resto do app.
- Sem biblioteca nova.

## Abordagens consideradas

| | Como | Bom | Ruim |
|---|---|---|---|
| A | Tabela nova de eventos, só daqui em diante | Completa | Nasce vazia |
| B | Montar o histórico na hora a partir de `dose` e `movimentacao_estoque` | Já tem o passado | Sem receita, sem desfazer, sem pessoas; "Desfazer" apaga a linha |
| **C (escolhida)** | Tabela nova de eventos **+ cópia do passado uma vez, na própria migration V14** | Passado e futuro, uma fonte só | Um pouco mais de trabalho |

Felipe escolheu a C ("as duas juntas"). Decisão de como fazer a C: a migration copia o passado
para a mesma tabela, então a tela lê **um lugar só** — nada de juntar duas fontes na hora.

## Como fica

### 1. Histórico (aba nova "Histórico" no paciente)

Quinta aba, depois de "Pessoas". Lista agrupada por dia no fuso do paciente ("Hoje", "Ontem",
"sex., 26/12"), cada linha com hora, quem fez e o quê:

```
Hoje
 08:05  Ana marcou Tomei: Losartana 50 mg (1 comprimido)
 07:40  Felipe comprou 30 comprimidos de Losartana
Ontem
 21:10  Ana desfez o Tomei de Metformina das 20:00
 20:30  Receita da Losartana mudou: 08:00 e 20:00
 08:00  Dose das 08:00 de Metformina não foi marcada
```

Mostra 50 por vez, com "Ver mais" no fim. Vazio: "Nada aconteceu ainda."

**O que vira evento** (daqui em diante, gravado na mesma transação da ação):

- Dose: marcou Tomei (com a hora em que tomou, se for outra), Pulei, desfez, **não foi
  marcada** (quando o sistema marca como perdida; autor: ninguém).
- Estoque: comprou X; corrigiu a quantidade para X.
- Remédio: cadastrou, editou, parou de tomar, voltou a tomar.
- Receita: cadastrou, mudou, encerrou (com os horários ou "de X em X horas").
- Pessoas: convidou alguém (pelo nome ou e-mail), aceitou o convite (entrou), saiu, foi
  removido; deu acesso ao próprio paciente.
- Paciente: editou os dados (sem dizer o quê — observações são dado sensível).

**O passado copiado pela V14**: doses TOMADA/PULADA (autor `registrada_por`, hora
`registrada_em`), doses PERDIDA (sem autor), entradas e ajustes de estoque (autor
`usuario_id`), remédios e receitas cadastrados (sem autor, pela `criado_em`).

**Como guardar**: tabela `evento_paciente` com paciente (apaga junto com o paciente), tipo,
quando, autor (conta; vira nulo se a conta for apagada — aparece "Alguém") e um **retrato**
do que precisa aparecer (nome do remédio, quantidade, horários, nome de quem entrou), para
que renomear ou parar o remédio não mude o passado.

### 2. Calendário do mês (no Painel, abaixo do gráfico)

```
   ‹  dezembro de 2026  ›
 D  S  T  Q  Q  S  S
       1  2  3  4  5
 6  7  8  9 10 11 12      ■ 90% ou mais
...                       ■ 60% a 89%
27 28 29 30 31            ■ menos de 60%
                          □ sem dose / ainda não chegou
```

- Cores pela adesão do dia (a mesma conta do Painel: tomadas ÷ doses que já venceram):
  verde ≥ 90, amarelo 60–89, vermelho < 60, cinza sem número (sem dose, futuro, ou nada
  venceu ainda). Hoje tem contorno.
- Setas para meses anteriores (até o mês do primeiro remédio cadastrado); não passa do mês atual.
- Tocar no dia abre as doses daquele dia (o que a aba "Hoje" do paciente já mostra para uma
  data), só para ver.
- Acessível: cada dia tem rótulo falado ("26 de dezembro: 85% das doses tomadas") e a legenda
  fica sempre visível — a cor não é a única pista.

### 3. Lista de compras (item "Compras" no menu de baixo)

Quarto item no menu de baixo (Hoje, Pacientes, Compras, Convites), com o número de remédios
na lista. Junta **todos** os pacientes com vínculo ativo da pessoa.

```
Compras
 Dona Maria
  Losartana 50 mg          acaba em 3 dias
  Comprar 60 comprimidos (para 30 dias)      [Comprei]
 Felipe
  Vitamina D                acabou
  Comprar 30 cápsulas (para 30 dias)         [Comprei]

 [ Mandar no WhatsApp ]
```

- Entra na lista: remédio ativo, com receita em uso, que acaba em **até 7 dias** ou que já
  está com o selo "Acabando" (o aviso que a pessoa escolheu, que pode ser maior que 7).
  Sem receita (sem consumo) não entra.
- Quanto comprar: o que falta para cobrir 30 dias de uso, arredondado para cima na unidade
  do remédio.
- "Comprei" abre o mesmo diálogo do "Comprei mais"; só aparece para quem pode editar o
  remédio. Depois de comprar, a lista se atualiza.
- "Mandar no WhatsApp" abre o WhatsApp com o texto pronto, agrupado por paciente:
  `Lista de remédios para comprar:` / `Dona Maria` / `- Losartana 50 mg: 60 comprimidos (acaba em 3 dias)`.
- Vazio: "Nada para comprar nesta semana."

## Fica a critério de quem implementar

- Nomes de rotas, DTOs e o formato exato do retrato do evento (colunas ou JSON).
- Como paginar o histórico (cursor por data é o esperado).
- Se o calendário reaproveita o cálculo do Painel ou ganha uma rota própria por mês.
- Se o "Baixar meus dados" passa a incluir os eventos de que a pessoa é autora (desejável, pela
  LGPD).
- Ajustes de layout se cinco abas não couberem bem em 390px (conferir no navegador).
