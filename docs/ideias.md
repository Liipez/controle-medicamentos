# Ideias para o futuro

Ideias anotadas em 27/12/2026, depois de terminar as telas do front. O app vai ser **usado de
verdade** por uma família, então a ordem é: primeiro o que evita esquecer a dose, depois o resto.

## Para o idoso (quem toma o remédio)

1. ✅ **Modo tela grande:** só a próxima dose, com a foto do remédio e um botão "Tomei" enorme.
   Pensado para o próprio idoso usar sozinho, sem menus.
2. ✅ **App instalável no celular (PWA)** com **notificação na hora da dose**, além do e-mail.
   - Depois: **ligar o celular do idoso com um código** de 6 dígitos (sem e-mail e senha),
     gerado pela família. Escolhido para depois da Etapa 2 (opção C).
3. **Foto da caixa ou do comprimido** em cada remédio, para reconhecer pela imagem.

## Para a família (quem cuida)

4. ✅ **Linha do tempo:** "Ana marcou Tomei às 08:05", "Felipe comprou 30 comprimidos",
   "Receita da Losartana mudou".
5. ✅ **Calendário do mês** com cada dia colorido pela adesão (verde, amarelo, vermelho).
6. ✅ **Lista de compras automática:** o que acaba nesta semana, com botão para mandar no WhatsApp.

## Para a saúde

7. **Medições:** pressão, glicose e peso, que aparecem também no PDF para o médico.
8. **Consultas e validade da receita:** lembrar da consulta e avisar quando a receita
   (principalmente a de remédio controlado) vai vencer.
9. **Busca na lista oficial de remédios da Anvisa** (dados abertos), que completa o nome
   e a concentração enquanto a pessoa digita.

## Para o portfólio e a qualidade

10. **Botão "Entrar como demonstração"** com dados de exemplo, para quem quer só olhar.
11. **Testes no navegador (Playwright)** rodando na CI a cada push.
12. **Tamanho da letra ajustável** e **modo escuro**.
13. **Imagens das telas no README** e o link do app no ar.

## Ordem combinada

1. Fechar as lacunas do que já existe (feito, PR #8).
2. App instalável com notificação no celular e modo tela grande (ideias 1 e 2) (feito, PR #9).
3. Linha do tempo, calendário do mês e lista de compras (ideias 4, 5 e 6) (feito, Etapa 3).
4. Depois: a demonstração (ideia 10).
