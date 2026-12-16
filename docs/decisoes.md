# inutri — decisões

As decisões são tomadas em brainstorming com o dono que está na sessão, e essa decisão é final. Cada decisão fica aqui registada com o que se decidiu, quem decidiu, a data e porquê, e depois transforma-se em tarefas de execução no Jira. O quadro do Jira só tem tarefas de execução: trabalho com resultado visível na app ou no website.

As mais recentes ficam no topo.

## 16 de dezembro de 2026 — marca: a paciente é sempre "tu", nomes dos perímetros, "Relatórios" e semente suave (INU-115)

- **Decisão:**
  1. **A paciente é tratada por "tu" em tudo o que lê**, também fora da app: emails, página e email de consentimento, política de privacidade, página pública de marcações e PDF do plano. O website continua formal com a nutricionista.
  2. **Os perímetros chamam-se "Perímetro da cintura" e "Perímetro da anca"**, iguais na app, no website, no feedback semanal, nos relatórios e no PDF. Deixam de se usar "Cintura", "Anca" sozinha e "Perímetro abdominal". A pergunta 10 do feedback semanal passa a ser "Peso e perímetro da cintura (opcionais)".
  3. **O website diz "Relatórios"**, e não "Reports".
  4. **A paleta ganha a semente suave `#5E574F`**, um tom da semente, só para texto secundário (ajudas, datas, legendas), nunca para títulos nem botões. Tem um contraste de pelo menos 5,8:1 sobre o creme, o branco, o verde claro e o salmão claro. Não entra nenhuma outra cor: as que estão fora da paleta passam a usar estes tokens.
  5. **A profissional continua a ser tratada no feminino** ("a tua nutricionista", "juntas").
- **Quem:** Inês Nascimento. O ponto 4 foi deixado ao critério da sessão ("se dá mais equilíbrio, sem fugir da paleta da melancia"), que escolheu o tom que o website já usava, por ser da família da semente e ter bom contraste.
- **Porquê:** a revisão de marca de 16/12/2026 encontrou a paciente tratada por "você" no consentimento e na política e por "tu" no resto, três nomes para a cintura, uma palavra inglesa no menu e um cinzento fora da paleta. Também encontrou texto vermelho nos erros e salmão como cor de texto no PDF, que já iam contra a regra da marca.
- **Muda:** a pergunta 10 do feedback semanal (23 de novembro, abaixo), que dizia "perímetro abdominal". A paleta da INU-3 (23 de novembro) ganha uma cor de apoio.
- **Tarefas:** INU-115 (este registo e o `CLAUDE.md`), INU-116 (app: textos e cores), INU-117 (website e emails: textos e cores). Mudar o texto do consentimento muda a sua versão.

## 13 de dezembro de 2026 — lista de espera: aparece sempre, e uma vaga avisa todas (INU-97)

- **Decisão:**
  1. **A app mostra sempre "Avisa-me se abrir uma vaga mais cedo"** a quem ainda não está na lista desse tipo de consulta, seja qual for a primeira vaga. Não há um número mínimo de dias: é a paciente que decide.
  2. **Quando abre uma vaga, são avisadas ao mesmo tempo todas as pacientes da lista a quem ela serve** (o mesmo tipo de consulta, antes da data que cada uma indicou). **A primeira a pedir fica com a vaga**; as outras continuam na lista e são avisadas da próxima.
  3. Deixa de haver vez na lista. Uma vaga não fica reservada, não tem prazo de resposta e não é preciso recusá-la: basta não a pedir.
  4. Só recebe estes avisos quem se inscreveu na lista de espera.
- **Quem:** Inês Nascimento. Substitui as respostas que deu antes, no mesmo dia (21 dias; sem prazo; 24 horas para responder e recusar sem perder o lugar).
- **Porquê:** a paciente pode querer uma vaga mais cedo mesmo que a agenda já permita marcar. Avisar todas é mais simples e preenche as vagas mais depressa; em troca, a ordem de entrada deixa de dar prioridade.
- **Muda:** o ponto 6 da decisão da INU-93 (8 de dezembro, abaixo), que avisava só a primeira da lista. Também deixa de haver a condição "se a primeira vaga for longe" da INU-97.
- **Continua a valer:** o pedido precisa da aprovação da nutricionista; se o recusar, as restantes são avisadas outra vez. A nutricionista pode oferecer uma vaga à mão a uma só paciente, e isso também não a reserva. Avisos só na app e por email, sem dados de saúde.
- **Modelo de dados:** [modelo-de-dados.md](modelo-de-dados.md), "Waitlist rules", num pull request próprio, antes da migração. Sem tabelas nem campos novos.

## 13 de dezembro de 2026 — guia de compras por grupos de alimentos, com a lista de compras do plano (INU-110)

- **Decisão:**
  1. **O guia de compras é organizado por grupos de alimentos**, não por alimento: proteína (carne, peixe, ovos) · laticínios · fruta · hortícolas · cereais e tubérculos · leguminosas · gorduras, mais bebidas e outros para o que não cabe nos primeiros.
  2. **Lista de compras do plano, gerada a partir dos cálculos:** cada grupo com a quantidade por dia e para a semana. É **editável pela nutricionista** numa janela ao lado dos cálculos, como o plano da paciente (INU-79): por exemplo "Fruta: maçã, pera, laranja, kiwi… à tua escolha". Enquanto um grupo não é editado, acompanha os cálculos; depois de editado, mantém-se, com "Atualizar a partir dos cálculos". Publica-se com o plano.
  3. **A quantidade gerada sai em gramas**, porque os cálculos só têm gramas ("Fruta: 300 g por dia, 2,1 kg na semana"). Para dizer "2 peças por dia, 14 na semana", a nutricionista escreve-o. A base de alimentos não guarda o peso por peça.
  4. **Supermercados como sugestões em cada grupo:** os alimentos **e os produtos** que a nutricionista marcou num supermercado aparecem como ideias nesse grupo ("No Lidl: iogurte grego ligeiro, queijo fresco magro"). Passa a ser possível marcar também os produtos com código de barras, e não só os alimentos.
  5. **Leitor de código de barras:** diz a que grupo o produto pertence e se esse grupo está na lista da paciente ("Laticínios: está na tua lista"). Um produto desconhecido continua a chegar aos reports (INU-27).
  6. **Receitas:** "Pôr os ingredientes na lista" fica para depois da primeira versão.
- **Quem:** Inês Nascimento (os pontos 3 e 4, quanto às gramas e aos produtos, foram esclarecidos a 14/12/2026).
- **Porquê:** os alimentos dos cálculos são exemplos genéricos ("maçã", "peito de frango"); a paciente pode comprar outra fruta ou outra proteína.
- **Muda:** substitui o guia de compras por alimento decidido a 24/11/2026 ("são os alimentos do plano, filtrados pelo supermercado escolhido") e o ponto "a confirmar depois" da INU-79. O supermercado deixa de filtrar a lista: passa a dar ideias em cada grupo. O leitor deixa de dizer em que refeição do plano o produto entra.
- **Continua a valer:** só a nutricionista escreve a lista; nada é sugerido automaticamente além da cópia dos cálculos dela. A paciente continua a ler `plan_items` sem a app os mostrar (INU-80): já não para o guia nem para o leitor, mas porque o texto de uma refeição não editada vem dos cálculos.
- **Modelo de dados:** `foods.food_group`, que toma o lugar de `foods.section`; tabelas `product_supermarkets` e `plan_shopping_groups` (ver [modelo-de-dados.md](modelo-de-dados.md), "Foods and products" e "Shopping list").
- **Tarefas:** INU-110 (esta decisão e o modelo de dados), INU-111 (base de dados, migração no `inutri-web`), INU-112 (website: grupos na base de alimentos e lista de compras), INU-20 (app: guia de compras), INU-21 (app: leitor de código de barras).

## 13 de dezembro de 2026 — metas de seis micronutrientes na folha do plano, com valores de referência fixos (INU-109)

- **Decisão:** no topo da folha do plano, ao lado das somas do dia, o website mostra as metas de **fibra, cálcio, ferro, sódio, açúcares e gordura saturada**, com a diferença para cada meta. As metas são **valores de referência fixos**, iguais para todas as pacientes, exceto onde a referência depende do sexo ou da idade:

  | Nutriente | Referência para adultos | Tipo | Fonte |
  | --- | --- | --- | --- |
  | Fibra | 25 g/dia | mínimo | EFSA |
  | Cálcio | 1000 mg/dia (18 a 24 anos) · 950 mg/dia (25 anos ou mais) | mínimo | EFSA |
  | Ferro | 16 mg/dia (mulheres com menos de 50 anos) · 11 mg/dia (homens, e mulheres com 50 anos ou mais) | mínimo | EFSA |
  | Sódio | 2 g/dia | máximo | EFSA |
  | Açúcares | menos de 10 % da energia do plano | máximo | OMS |
  | Gordura saturada | menos de 10 % da energia do plano | máximo | OMS |

- **Sexo e idade** vêm da ficha clínica. Se faltarem, o website mostra o valor mais exigente e diz o que falta.
- **Açúcares:** a base de alimentos guarda os açúcares **totais**; a referência da OMS é para açúcares **livres**. O website diz isto junto à meta.
- **Só para a nutricionista, no website:** nunca no plano da paciente, na app nem no PDF. Nunca a vermelho.
- **Quem:** Inês Nascimento. Confirma os valores na revisão do pull request do website.
- **Porquê:** completa o ponto 5 da decisão de 7 de dezembro (INU-86), que deixou as metas de micronutrientes para uma decisão nova: com a meta ao lado da soma, a nutricionista vê logo o que falta no plano.
- **Muda:** o ponto 5 da INU-86 ("sem metas por agora") deixa de valer. Os valores estão num só sítio do código do website (`web/src/plans/microTargets.ts`).
- **Limite conhecido:** a base de alimentos ainda não guarda **ferro nem sódio**. Para esses dois, o website mostra a meta e diz que não há dados para a soma do dia. A soma entra na [INU-113](https://olegarioncnascimento.atlassian.net/browse/INU-113).

## 11 de dezembro de 2026 — correção: texto e versão da fonte do INSA (INU-108)

- **Não é uma decisão nova**, é a correção de um texto: o website (`web/src/foods/insa.ts`, desde a INU-9) e a app (INU-84) mostram a fonte «Fonte: Base de Dados da Composição de Alimentos. Instituto Nacional de Saúde Doutor Ricardo Jorge, I. P.- INSA. v 7.1 - 2026». Os documentos diziam «Tabela da Composição de Alimentos … v 7.0 – 2025», a versão verificada a 1 de dezembro (entrada abaixo, INU-38).
- **Muda:** o `CLAUDE.md` e os `docs/` passam a usar o texto e a versão que o produto mostra. As entradas antigas abaixo ficam como foram escritas, porque registam o que se decidiu nesse dia.
- **Continua a valer:** a fonte é obrigatória e visível, com a versão importada, onde há dados do INSA. A versão está num só sítio no código do website (`INSA_TABLE`).
- **Quem:** Olegário Nascimento pediu a correção.

## 10 de dezembro de 2026 — anamnese por secções, dia alimentar habitual e questionário antes da primeira consulta (INU-100)

- **Decisão (primeira versão):**
  1. **Anamnese por secções na ficha clínica**, preenchida na primeira consulta e atualizável a qualquer momento; cada secção mostra a data da última alteração. Secções: história clínica · medicação e suplementos (incluindo GLP-1: qual, desde quando, efeitos) · alergias e intolerâncias · história do peso · hábitos alimentares (horários, apetite, preferências e aversões, petiscar, refeições fora, quem cozinha) · **dia alimentar habitual** · estilo de vida (sono, stress, atividade física, álcool, tabaco) · sintomas digestivos · saúde da mulher · motivação e objetivos. **Substitui os campos de texto livre atuais da ficha**; o conteúdo que já existe passa para as secções correspondentes.
  2. **Dia alimentar habitual por refeição:** hora, onde come, o que come e a quantidade aproximada, bebidas; mais os petiscos entre refeições e as diferenças ao fim de semana.
  3. **Questionário antes da primeira consulta:** a paciente preenche uma parte da anamnese (dia alimentar habitual, horários, apetite, preferências e aversões, alergias e intolerâncias, medicação, história do peso, sono, atividade física, objetivos):
     - **na app**, se já a tiver;
     - **por um link no email**, se não tiver app (como o consentimento por email, INU-56 e INU-59).
     - Antes de responder, a paciente dá o consentimento: na app já o deu; na página do link aceita o texto do consentimento, que fica registado.
  4. **As respostas aparecem na anamnese do website, editáveis**, marcadas "Preenchido pela paciente em <data>". Se a paciente não preencheu, a anamnese aparece **em branco** para a nutricionista preencher na consulta.
  5. **Na folha do plano,** um painel recolhível com o dia alimentar habitual, para adaptar o plano à realidade da paciente.
  6. **Em cada consulta seguinte,** no separador "Consultas", uma revisão rápida "O que mudou desde a última consulta?" (medicação ou dose, sintomas, apetite, sono, atividade; recordatório das 24 horas opcional), com atalho para atualizar a secção da anamnese.
  7. **A anamnese continua privada:** a paciente nunca a lê, nem no website nem na app; só envia as suas respostas.
- **Quem:** Inês Nascimento.
- **Porquê:** o plano tem de partir da realidade da paciente; o questionário antes da consulta poupa tempo e a paciente chega preparada.
- **Muda:** os campos de texto livre da ficha clínica (`history`, `usual_medication`, `allergies`, `lab_results`, `habits`, `weight_history`, `goals`) dão lugar às secções da anamnese. O website passa a ter mais uma página sem login para pacientes: a página do questionário, aberta pelo link do email (ver CLAUDE.md). A nutricionista decide quando pede o questionário ("Enviar questionário antes da consulta"): chega por email a quem não tem app e aparece na app a quem a tem.
- **Continua a valer:** nenhuma recomendação médica. A secção de medicação é o que a paciente conta e a nutricionista anota; as doses de GLP-1 continuam a ser registadas à parte pela nutricionista (`doses`). Os emails nunca levam dados de saúde nem o nome.
- **Modelo de dados:** tabelas `anamnesis_sections`, `usual_day_meals`, `intake_requests` e `intake_responses`, funções do servidor para o questionário, e a revisão rápida em `clinical_notes` (ver [modelo-de-dados.md](modelo-de-dados.md), "Anamnesis and pre-consult questionnaire").
- **Tarefas:** INU-100 (esta decisão e o modelo de dados), INU-101 (base de dados, migração no `inutri-web`), INU-102 (website: anamnese na ficha clínica), INU-103 (website: questionário por email e página do link), INU-104 (app: questionário), INU-105 (website: dia habitual na folha do plano e revisão rápida nas consultas).

## 8 de dezembro de 2026 — agenda, marcações pela app, lista de espera e página pública (INU-93)

- **Decisão (primeira versão, por fases):**
  1. **A agenda é a página inicial do website:** vista do dia (por omissão) e da semana, com a hora, a paciente, o tipo de consulta, a duração, o preço e o local. A lista de pacientes continua no menu.
  2. **Tipos de consulta** definidos pela nutricionista: nome, duração e preço. O preço é **só informativo**: sem pagamentos online, por agora.
  3. **Locais editáveis:** presencial (nome e morada; pode haver vários consultórios) ou online. **No online, a nutricionista cola o link** da sua sala de videochamada. A inutri não cria links e não envia dados a serviços fora da UE.
  4. **Marcações à mão** pela nutricionista, ligadas à paciente (qualquer estado na app, incluindo "Sem app") e ao separador "Consultas" (INU-89).
  5. **Horários abertos:** a nutricionista abre períodos (um dia ou todas as semanas, horas, local, tipos de consulta aceites). As pacientes com app **pedem** uma marcação numa hora livre; **a nutricionista aprova ou recusa**; a paciente é avisada na app e por email, sem dados de saúde (por exemplo "A tua consulta de 12 de dezembro às 10h foi confirmada").
  6. **Lista de espera:** a paciente pode pedir para ficar em lista de espera por uma consulta mais cedo do que a primeira vaga. Quando abre uma vaga, a primeira da lista é avisada e pode pedi-la; o pedido continua a precisar de aprovação.
  7. **Página pública de marcações** para quem não tem a app: um calendário só com as vagas, nunca com nomes. A pessoa pede a marcação com nome, email e telefone, confirma o email, e a nutricionista aprova ou recusa; a resposta segue por email.
  8. **Avisos:** só na app (quando a paciente a abre) e por email, pela Brevo (UE). **Sem notificações push** nesta decisão: precisariam dos serviços da Apple e da Google, e seriam uma decisão nova.
- **Fases:** 1. agenda, tipos, locais e marcações à mão (INU-95) · 2. horários abertos e pedidos pela app (INU-96) · 3. lista de espera (INU-97) · 4. página pública (INU-98).
- **Quem:** Inês Nascimento.
- **Porquê:** a agenda organiza o dia de trabalho e liga-se às consultas. As marcações pela app, a lista de espera e a página pública poupam mensagens e telefonemas. O preço fica informativo e o link da videochamada é colado à mão para não juntar pagamentos nem serviços de fora da UE.
- **Muda:** o website deixa de ser só da nutricionista com uma exceção (a página do consentimento): passa a ter também a página pública de marcações, sem login (ver CLAUDE.md).
- **Modelo de dados:** tabelas `consult_types`, `locations`, `availability`, `appointments`, `waitlist` e `booking_requests` (ver [modelo-de-dados.md](modelo-de-dados.md), "Agenda").
- **Tarefas:** INU-93 (esta decisão e o modelo de dados), INU-94 (base de dados, migração no `inutri-web`), INU-95 (website: agenda), INU-96 (marcações pela app), INU-97 (lista de espera), INU-98 (página pública).

## 8 de dezembro de 2026 — a paciente continua a ler os alimentos do plano, sem a app os mostrar (INU-80)

- **Decisão:** nas versões publicadas, a paciente **continua a ler** `plan_items` (os alimentos e as gramas dos cálculos). A app **nunca os mostra**, nem valores por alimento: o ecrã do plano mostra só o plano da paciente (INU-79). Servem só o guia de compras (INU-20) e o leitor de código de barras (INU-21, "em que refeição do plano").
- **Quem:** Inês Nascimento.
- **Porquê:** o guia de compras e o leitor precisam dos alimentos do plano. Guardá-los à parte ao publicar dava mais trabalho e não protegia nada: os valores por alimento já estão na tabela `foods`, que qualquer pessoa com sessão lê. A regra que importa é o que a app mostra.
- **Tarefas:** INU-80 (modelo de dados). Responde ao ponto "a confirmar depois" da INU-79 sobre o guia de compras.

## 7 de dezembro de 2026 — separador "Consultas" com notas e objetivos (INU-89)

- **Decisão:**
  1. **Separador novo "Consultas"** na página da paciente, no website, depois da ficha clínica: Resumo e evolução · Ficha clínica (privada) · **Consultas** · Cálculos · Plano · Documentos.
  2. **A ficha clínica fica com o que se preenche na primeira consulta.** As notas de consulta saem da ficha clínica e passam para "Consultas".
  3. **Em cada consulta, uma entrada com a data:** as notas da consulta (privadas, como hoje) e os **objetivos definidos** (uma lista, por exemplo "comer devagar").
  4. **Na consulta seguinte, a nutricionista revê os objetivos anteriores** com os três estados da marca: *Correu bem* · *A construir* · *Ficou para a próxima*. Fica o histórico dos hábitos.
  5. **Os objetivos aparecem à paciente na app**, no separador Hábitos, em "Os teus objetivos": ela lê, não altera. As notas da consulta nunca aparecem à paciente.
- **Quem:** Inês Nascimento.
- **Porquê:** a ficha clínica preenche-se uma vez; as consultas mudam a cada encontro. Objetivos visíveis ajudam a paciente a lembrar-se do que combinaram, sem julgamento.
- **Modelo de dados:** as notas continuam em `clinical_notes`; tabela nova `consult_goals`, que a paciente lê e nunca escreve (ver [modelo-de-dados.md](modelo-de-dados.md)).
- **Tarefas:** INU-89 (esta decisão e o modelo de dados), INU-90 (base de dados, migração no `inutri-web`), INU-91 (website, separador "Consultas"), INU-92 (app, "Os teus objetivos" no separador Hábitos).

## 7 de dezembro de 2026 — "Cálculos" antes do plano, metas no topo da folha do plano, peso inicial e peso objetivo na ficha clínica (INU-86)

- **Decisão:**
  1. **Ordem da página da paciente no website:** Resumo e evolução · Ficha clínica (privada) · Cálculos · Plano · Documentos. A nutricionista trabalha por esta ordem.
  2. **"Necessidades" passa a chamar-se "Cálculos"**, em todo o website, com cada cálculo na sua janela: IMC, peso ideal, peso ajustado, energia, macronutrientes, água. As fórmulas, os dados de partida e o histórico ficam como na INU-76.
  3. **Topo da folha do plano:** só as **metas para aquele plano**, do último cálculo guardado (energia e macronutrientes), e as somas do dia do plano, com a diferença para cada meta. **Nunca o IMC nem os pesos** (ideal, ajustado, inicial ou objetivo). Só no website e só para a nutricionista: nunca no plano da paciente, na app nem no PDF.
  4. **Ficha clínica:** **peso inicial** e **peso objetivo** para preencher (opcionais), e uma janela com o cálculo do **peso ideal** (IMC 22, com o intervalo saudável) e do **peso ajustado** (25 %, usado com IMC ≥ 30), com as fórmulas da INU-76, a partir da altura e do peso inicial, para ajudar a escolher o peso objetivo. O peso objetivo aparece também no Resumo e evolução, ao lado do peso atual.
  5. **Micronutrientes: sem metas por agora.** O topo da folha do plano mostra só as **somas do dia** dos micronutrientes que a base de alimentos já guarda (fibra, açúcares, gordura saturada, cálcio), sem meta nem diferença. Nada muda no modelo de dados por causa deste ponto. Metas de micronutrientes, se vierem a ser precisas, são uma decisão nova.
- **Quem:** Inês Nascimento.
- **Porquê:** o website segue a ordem da consulta: recolher os dados, calcular, construir o plano. No topo do plano interessa o que o plano tem de cumprir, não o diagnóstico. O peso objetivo fica na ficha clínica privada porque é escolhido pela nutricionista na primeira consulta, com a ajuda do peso ideal e do peso ajustado. As metas de micronutrientes ficam de fora por agora: as somas do dia chegam para a nutricionista ver o plano.
- **Muda:** o separador "Necessidades" (INU-78) muda de nome e de lugar, sem mudar as fórmulas. Tarefas: INU-86 (esta decisão e o modelo de dados), INU-85 (website: separador Cálculos e metas no topo da folha do plano), INU-87 (base de dados: peso inicial e peso objetivo, migração no `inutri-web`), INU-88 (website: peso inicial, peso objetivo e janela do peso ideal e ajustado na ficha clínica).

## 7 de dezembro de 2026 — plano da paciente editável ao lado dos cálculos, na app e no PDF (INU-79)

- **Decisão:**
  1. **Duas partes na folha do plano (website):**
     - **Cálculos, só da nutricionista:** os alimentos, as gramas e as somas, como hoje (INU-10).
     - **Plano da paciente:** numa janela ao lado dos cálculos, preenchida a partir deles e **editável**. A nutricionista pode, por exemplo, calcular com "100 g de peito de frango" e escrever para a paciente "100 g de carne, peixe ou 2 ovos".
  2. **O que a paciente vê é sempre o plano da paciente**, nunca os cálculos: na app e no PDF.
  3. **Quantidade antes do alimento:** "100 g de peito de frango", e não "peito de frango 100 g".
  4. **Hora de cada refeição** no plano da paciente (por exemplo 8h, 10h30).
  5. **Valores nutricionais:** nunca por alimento para a paciente. **Por refeição** podem aparecer, e a nutricionista pode retirá-los em cada refeição (aparecem por omissão). Quando aparecem e vêm da Tabela do INSA, levam a linha da fonte (INU-38).
  6. **Atualizar a partir dos cálculos:** enquanto a nutricionista não mexe no texto de uma refeição, ele acompanha os cálculos. Depois de editado, os cálculos não o apagam; há um botão "Atualizar a partir dos cálculos" por refeição.
  7. **Design do PDF:** o do modelo "Plano alimentar" ([mockup/Plano-PDF.pptx](mockup/Plano-PDF.pptx)): paleta melancia, capa com os dados da paciente e a mensagem, "O teu dia" com as refeições por hora, assinatura e contactos no rodapé. O PDF leva a capa, "O teu dia" e a nota da nutricionista. As páginas fixas do modelo (equivalências, gordura, água, fibra, recomendações) ficam como documentos de apoio na biblioteca (INU-61).
  8. **Contactos da nutricionista no PDF:** cédula profissional, telefone e email, guardados no perfil da nutricionista.
  9. **Continua a valer:** só a nutricionista cria e altera o plano; cada plano é feito à mão; nada é gerado ou sugerido automaticamente (o texto de partida é só a cópia dos cálculos que ela fez).
- **Quem:** Inês Nascimento.
- **Porquê:** os cálculos precisam de alimentos concretos, mas a paciente precisa de liberdade e de um texto claro. Mostrar valores por alimento convida a contar calorias, o que vai contra a marca.
- **A confirmar depois:** o guia de compras (INU-20) continua a usar os alimentos dos cálculos.
- **Tarefas:** INU-79 (esta decisão e o modelo do PDF), INU-80 (modelo de dados), INU-81 (base de dados, migração no `inutri-web`), INU-82 (website, janela "Plano da paciente"), INU-83 (website, PDF com o design do modelo), INU-84 (app, o plano mostra o plano da paciente).

## 4 de dezembro de 2026 — separador de necessidades nutricionais na página da paciente (INU-76)

- **Decisão:** a página da paciente, no website, ganha o separador **"Necessidades"**, com os cálculos das necessidades nutricionais. É só para a nutricionista e **nunca aparece na app**. São valores de referência: a nutricionista ajusta tudo à mão, e o plano continua a ser feito à mão.
  1. **Dados de partida**, pré-preenchidos e editáveis em cada cálculo:
     - **peso** e **perímetro da cintura**: as últimas medições confirmadas;
     - **altura** e **data de nascimento** (idade): da ficha clínica;
     - **género** (Feminino · Masculino): campo novo na **ficha clínica privada**;
     - **nível de atividade**: o da INU-65.
  2. **IMC** com a classificação da OMS: baixo peso < 18,5 · normal 18,5–24,9 · excesso de peso 25–29,9 · obesidade I 30–34,9 · obesidade II 35–39,9 · obesidade III ≥ 40.
  3. **Perímetro da cintura** com o nível de risco da OMS, por género:
     - mulheres: aumentado a partir de 80 cm, muito aumentado a partir de 88 cm;
     - homens: aumentado a partir de 94 cm, muito aumentado a partir de 102 cm.
  4. **Metabolismo basal:** fórmula de **Mifflin-St Jeor**.
  5. **Necessidades energéticas:** basal × fator de atividade, que a nutricionista pode alterar.
     - Sedentária **1,2**
     - Atividade moderada **1,55**
     - Atividade intensa **1,725**
  6. **Peso ideal:** IMC 22 × altura², com o intervalo de peso saudável (IMC 18,5–24,9).
  7. **Peso ajustado:** ideal + 0,25 × (atual − ideal). Usa-se quando o IMC ≥ 30.
  8. **Necessidades hídricas:** intervalo de **30–35 ml por kg** (peso ajustado quando o IMC ≥ 30).
  9. **Objetivo e macronutrientes.** O objetivo dá as kcal de destino e as percentagens de partida (proteína / hidratos / gordura da energia):
     - **perda de peso:** −500 kcal, 25 / 45 / 30;
     - **manutenção:** 20 / 50 / 30;
     - **ganho de massa:** +300 kcal, 25 / 50 / 25.
  10. **Caso clínico GLP-1:** a proteína parte de **1,2 g por kg de peso ajustado**, e nunca fica abaixo de 25 %. Os hidratos e a gordura dividem o resto em 60 / 40.
  11. **Ajuste à mão:** a nutricionista ajusta livremente as kcal e as percentagens, e vê os gramas de cada macronutriente.
  12. **Cada cálculo fica guardado com a data**, com os dados usados e as metas escolhidas, para se ver a evolução. Um cálculo guardado não muda depois, mesmo que mudem as fórmulas ou as medições.
  13. Sem altura, género ou data de nascimento, o separador diz o que falta em vez de calcular.
- **Quem:** Inês Nascimento.
- **Porquê:** a nutricionista faz estes cálculos em todas as consultas. Tê-los na página da paciente, com os dados que já lá estão, poupa tempo e evita erros de cópia. Guardá-los com a data mostra como as necessidades mudam ao longo do acompanhamento. O género fica na ficha clínica privada porque só serve às fórmulas e à classificação da cintura.
- **Tarefas:** INU-76 (esta decisão e o modelo de dados), INU-77 (base de dados, migração no `inutri-web`), INU-78 (website, separador "Necessidades").

## 4 de dezembro de 2026 — separadores da app (Início, Nutrição, Progresso, Hábitos), receitas, ferramentas e diário (INU-70)

- **Decisão (primeira versão):**
  1. **Quatro separadores na app:** **Início · Nutrição · Progresso · Hábitos**, em vez de Início, Plano, Compras, Evolução e Documentos.
  2. **Regra de arrumação**, simples para a paciente:
     - **Nutrição:** o que a nutricionista lhe dá, só para ler. De cima para baixo: plano, receitas, guia de compras, documentos de apoio.
     - **Hábitos:** o que a paciente faz e regista. "O que estás a manter" (do feedback semanal) e as ferramentas de acompanhamento alimentar escolhidas pela nutricionista. Mais tarde, a atividade física (INU-65) e o diário alimentar.
     - **Progresso:** os resultados ao longo do tempo (gráficos, medições, doses). É o antigo "Evolução": "Progresso" é mais caloroso e motivador.
  3. **Receitas e ferramentas na biblioteca de documentos:** cada documento da biblioteca tem uma **categoria**: documento, receita ou ferramenta. As receitas aparecem na secção Receitas da Nutrição, as ferramentas nos Hábitos e os outros nos documentos de apoio. A nutricionista continua a escolher o que dá a cada paciente (INU-61). A app nunca sugere nada sozinha.
  4. **Na app, "Ferramentas"**, nunca "coaching". "Coaching alimentar" fica para a comunicação da clínica.
  5. **Uma ficha de registo alimentar em PDF** pode ser dada como ferramenta a quem precisar, antes de existir o diário na app.
- **Decisão (depois da primeira versão):**
  6. **Diário alimentar na app**, no separador Hábitos, ativado pela nutricionista só para as pacientes que precisam, com o atalho "Registar refeição" no Início. Regista-se a refeição e também a fome antes e depois, onde e com quem. Sem "bom" ou "mau", sem vermelho e sem pontuações. Se houver calorias, aparecem só à nutricionista, no website. A estimativa por IA, se existir, é feita num serviço alojado na Europa e consta do consentimento.
  7. **"Perguntar à nutricionista":** um botão no Início, não um chat nem um separador. Mostra o prazo de resposta escolhido pela nutricionista (por exemplo "A Inês responde em até 2 dias úteis") e o aviso "Em caso de urgência ou sobre a medicação, fala com o teu médico". Até lá, as perguntas chegam no fim do feedback semanal.
  8. **Receitas com ingredientes e passos** ligadas ao plano ("Ideias para este lanche") e ao guia de compras ("Pôr os ingredientes no guia de compras"). Ferramentas interativas cujas respostas chegam aos relatórios.
- **Cuidados de marca:** os títulos das receitas não prometem resultados ("Panquecas de aveia e banana", nunca "para emagrecer" nem "detox"). Os valores nutricionais a partir do INSA levam a linha da fonte. As ferramentas usam convites ("Experimenta…", "Esta semana, repara em…"), nunca ordens.
- **Quem:** Inês Nascimento, com o Branding Manager.
- **Porquê:** a app passa a estar organizada pelas áreas da vida da paciente e não por funcionalidades. Quatro separadores cabem bem no telemóvel. O acompanhamento alimentar reforça a promessa da marca (hábitos e acompanhamento, não dieta), e as promessas mantêm-se: só a nutricionista cria planos e coloca conteúdo, e a paciente só lê o que vem dela.
- **Muda:** os separadores da app construídos nas INU-16, INU-18 e INU-19 são reorganizados, sem mudar o que cada ecrã faz. Tarefas (primeira versão): INU-71 (maqueta), INU-72 (modelo de dados), INU-73 (base de dados), INU-74 (website) e INU-75 (app). Os pontos 6, 7 e 8 ainda não têm tarefa.

## 3 de dezembro de 2026 — nível de atividade física agora; passos e desafios depois (INU-65)

- **Decisão (primeira versão):** na página da paciente, no website, há o campo **"Nível de atividade física"**: **Sedentária · Atividade moderada · Atividade intensa**. É preenchido só pela nutricionista e é opcional. Funciona para qualquer paciente, com ou sem app.
- **Decisão (depois da primeira versão, um bloco próprio, a decidir em detalhe nessa altura):**
  1. **Passos:** a app lê os passos do telemóvel ou do relógio, pelo Health Connect (Android) e pelo Apple Health (iPhone), com autorização da paciente. Não tem custos de serviço.
  2. **Metas e desafios por nível:** a nutricionista define, para cada nível, uma meta diária de passos e um desafio semanal, e pode mudar a meta de uma paciente em particular (por exemplo, mobilidade reduzida). A app aplica estas regras e nunca inventa metas nem dá conselhos.
  3. **No feedback semanal:** ao fechar a semana, a app avalia sozinha o desafio ("Desafio cumprido!" ou "Faltaram 1 200 passos") e mostra-o com os três estados do feedback: *Correu bem* (cumprido); *A construir* (perto, com um limite definido pela nutricionista); *Ficou para a próxima* (longe).
  4. O desafio entra em "o que estás a manter". Sem dados de passos, aparece "Sem dados de passos esta semana" e **não conta como falha**.
  5. **No website:** o desafio aparece nos reports e na evolução, ao lado dos outros comportamentos e do peso, como fator de progresso na mudança de hábitos.
  6. A atividade física é um dado de saúde: fica no servidor europeu, e o consentimento tem de a mencionar.
- **Quem:** Inês Nascimento.
- **Porquê:** a atividade física faz parte da mudança de hábitos que o produto acompanha. O nível de atividade é útil desde já para a nutricionista. Os passos e os desafios precisam de ligação ao Health Connect e ao Apple Health, de autorizações nas lojas e de testes em telemóveis reais, o que atrasaria a primeira versão.
- **Tarefas (primeira versão):** modelo de dados (docs/modelo-de-dados.md), base de dados (migração no `inutri-web`) e website (campo na página da paciente).

## 2 de dezembro de 2026 — biblioteca de documentos de apoio, escolhidos por paciente (INU-61)

- **Decisão:** os documentos de apoio ficam numa **biblioteca da nutricionista**, no website, e ela escolhe quais dá a cada paciente.
  1. **Biblioteca:** a nutricionista carrega cada documento (PDF, guias, ferramentas) **uma só vez**, com um nome.
  2. **Escolher por paciente:** na página de cada paciente, a nutricionista **marca os documentos da biblioteca** que quer dar a essa paciente e desmarca os que quer retirar. A paciente só vê os documentos marcados para ela.
  3. **Carregar a partir da paciente:** um documento carregado na página da paciente entra na biblioteca e fica logo marcado para ela.
  4. **Atualizar um documento:** trocar o ficheiro na biblioteca atualiza-o para todas as pacientes que o têm, e aparece-lhes como **"Atualizado"**.
  5. **Retirar da biblioteca:** o website avisa quantas pacientes têm o documento e, se a nutricionista confirmar, retira-o também a essas pacientes.
  6. **Continua a valer:** só a nutricionista adiciona documentos e a paciente só lê; tudo funciona com pacientes "Sem app" (descarregar ou imprimir na consulta, INU-48).
- **Quem:** Inês Nascimento.
- **Porquê:** a nutricionista usa os mesmos guias com muitas pacientes. Uma biblioteca evita carregar o mesmo ficheiro várias vezes e permite atualizar um guia num só sítio.
- **Muda:** "carregar documentos de apoio" (primeira versão, INU-12) passa de documentos carregados em cada paciente para uma biblioteca com documentos escolhidos por paciente. Tarefas: INU-62 (modelo de dados), INU-63 (base de dados), INU-12 (website) e INU-16 (app) atualizadas.

## 2 de dezembro de 2026 — consentimento na app ou por email; manual só sem email (INU-56)

- **Decisão:** o consentimento é dado **sempre pela própria paciente, na app ou por email**.
  1. **Paciente com app:** dá o consentimento no primeiro acesso à app (INU-22).
  2. **Paciente sem app, com email:** a nutricionista pede o consentimento no website. A paciente recebe um email com o texto e um **link para uma página simples** onde carrega em **"Aceito"**. Fica registado sozinho, com a data e a versão do texto. O link serve uma vez e expira, e não leva dados de saúde nem o nome.
  3. **Paciente sem email:** só neste caso há **consentimento manual**: a nutricionista marca no website "Consentimento recebido", com a data e a versão do texto, e pode anexar o documento assinado (parte privada, bucket `clinical`, nunca enviado para a app).
  4. **Se depois aderir à app,** dá também o consentimento no primeiro acesso; ficam os dois registados.
  5. Enquanto não houver consentimento registado, o website mostra **"Consentimento por registar"** na lista e na página da paciente. O aviso **não bloqueia** o trabalho da nutricionista.
  6. Os textos legais (consentimento, política de privacidade, prazo de conservação) continuam a vir do jurista, antes de haver pacientes reais.
- **Quem:** Inês Nascimento.
- **Porquê:** a paciente sem app também tem dados de saúde no website (RGPD, categoria especial). O consentimento dado pela própria paciente fica provado e registado sem depender de papel; o manual fica só para quem não tem email.
- **Muda:** a página para aceitar o consentimento é a **única página do website para pacientes** (sem login, só com o link do email). Fecha o ponto "Em aberto" da INU-48. Tarefas: INU-57 (modelo de dados), INU-58 (base de dados), INU-59 (website), INU-22 (app).

## 2 de dezembro de 2026 — dia do feedback, peso no feedback e fome (INU-54)

- **Decisão:**
  1. **Dia do feedback a partir da primeira consulta.** O feedback não depende de um dia da semana escolhido: conta-se a partir da **primeira consulta** (`first_consult_date`). A primeira semana vai do dia seguinte à consulta até ao 7.º dia, e o feedback abre **8 dias depois da consulta**; a partir daí, de **7 em 7 dias**. Consultas seguintes não recomeçam a contagem. O feedback de cada semana abre no dia de feedback e **fica aberto até ao dia de feedback seguinte**. Exemplo: consulta a 2 de dezembro → semana de 3 a 9 de dezembro, feedback de 10 a 16 de dezembro; semana seguinte de 10 a 16, feedback de 17 a 23. O campo `feedback_weekday` deixa de ser usado.
  2. **Peso e perímetro do feedback entram nas medições** como medições da paciente, "a confirmar" (`recorded_by = patient`, `pending`), e só entram no gráfico de evolução depois de a nutricionista as confirmar. Ficam também nas respostas do feedback.
  3. **Fome e apetite são só informativos:** não se avaliam como melhor ou pior, por isso não têm estado.
- **Quem:** Inês Nascimento.
- **Porquê:** surgiram ao construir o feedback semanal na app (INU-17). O ritmo do acompanhamento é o da consulta, não um dia da semana fixo; o peso semanal da paciente faz parte da evolução, mas só depois de a nutricionista o ver; e a fome não é um comportamento a melhorar.
- **Muda:** o lembrete do feedback (INU-26) passa a ser no dia de feedback calculado a partir da primeira consulta, não num dia definido pela nutricionista.

## 2 de dezembro de 2026 — o website funciona sem a app (INU-48)

- **Decisão:** a app é uma ferramenta a mais, não uma condição. A nutricionista trabalha com cada paciente no website, tenha ela a app ou não.
  1. **Criar a paciente sem a convidar para a app.** Ao criar: nome, grupo (com ou sem GLP-1) e **data da consulta**, que vem com a data de hoje e é editável. O **email é opcional**. O convite é um **botão separado**, "Convidar para a app", usado quando a nutricionista quiser (na consulta, mais tarde ou nunca); para convidar, o email passa a ser obrigatório. Estados na app: **Sem app** (ao criar) · Convidada · Ativa · Desativada.
  2. **A "próxima consulta" sai do formulário de criar paciente.** Continua opcional: define-se mais tarde, na página da paciente. Na lista aparece "Por marcar" enquanto não estiver definida.
  3. **Tudo no website funciona sem a app.** A ficha da paciente, o historial clínico, as pesagens e medições, as doses, a folha de cálculo do plano, as indicações e os documentos de apoio ficam sempre acessíveis e editáveis, seja qual for o estado na app. Só depende da app o que vem da paciente: feedback semanal, medições registadas por ela e lembretes.
  4. **Plano para imprimir ou em PDF.** Na folha do plano, um botão "Imprimir / Guardar PDF" gera uma versão arrumada do plano (refeições, alimentos e quantidades, indicações, dados da paciente, assinatura da nutricionista, paleta melancia), para a paciente sair da consulta com o plano em papel ou em PDF. O PDF é gerado **no próprio browser**, sem passar por serviços externos (dados de saúde só na Europa). Leva a fonte do INSA quando o plano usa alimentos do INSA (INU-38). Os documentos de apoio também se descarregam ou imprimem a partir da página da paciente.
- **Quem:** Inês Nascimento.
- **Porquê:** a paciente pode sair da consulta só com o plano impresso ou em PDF, e nem todas vão usar a app. A nutricionista precisa de ter o processo completo de cada paciente no website desde a primeira consulta, mesmo antes do convite ou sem ele.
- **Muda:** "criar paciente e convidar para a app" (primeira versão, INU-7) passa a ser dois passos separados; "as contas da app são criadas só pela nutricionista" mantém-se, mas a conta só existe quando ela convida.
- **Fora, por agora:** enviar o PDF por email a partir do website; um PDF com a evolução (gráficos).
- **Resolvido (INU-56, 2 de dezembro de 2026):** o **consentimento das pacientes sem app** é dado por email, com um link para aceitar; o consentimento manual, registado pela nutricionista, só existe para pacientes sem email. Ver a entrada "consentimento na app ou por email".
- **Tarefas que saem daqui:** modelo de dados (docs/modelo-de-dados.md) e migração (inutri-web); website: criar paciente sem app, data da consulta e botão "Convidar para a app"; website: plano em PDF ou impressão; INU-8, INU-10, INU-11, INU-12 e INU-13 atualizadas para funcionarem sem a app.

## 1 de dezembro de 2026 — a paciente define e recupera a palavra-passe na app (INU-40)

- **Decisão:** a paciente **define e recupera a palavra-passe dentro da app**, não numa página web. Os pacientes só usam a app; o website é só para a nutricionista. Quando a nutricionista cria a conta, a paciente recebe um **email com um código e um link que abre a app** no ecrã de definir a palavra-passe; se o link não abrir a app, escreve o código à mão. A recuperação é igual: a app pede o email e chega um código por email. **Não há página web para pacientes.** Os emails continuam a não levar dados de saúde. Substitui "página web simples" da decisão "Login da paciente (app)".
- **Quem:** Olegário Nascimento.
- **Porquê:** a paciente só usa a app, por isso fazer o resto num website era um passo a mais e uma página a manter.
- **Cai com isto:** a página web de palavra-passe e o email de "código de entrada da nutricionista" da INU-24 (o segundo passo por email já tinha caído na INU-37).
- **Em aberto (a confirmar antes de construir a INU-24 e a INU-15):** (1) que a Supabase Auth permite o código no email de convite e de recuperação e o aceita na app; (2) como o link do email abre a app: a maior parte dos clientes de email só aceita links `https`, e abrir a app a partir de um link `https` (links universais) precisa de um endereço que controlemos, por isso, sem domínio, o código escrito à mão é o caminho que funciona sempre; (3) **quem envia os emails**: a Brevo continua a ser o remetente (decisão "Envio de emails"), mas só com um **remetente temporário**, verificado na Brevo, sem domínio nosso; sem domínio, o Gmail e o Outlook podem mandar os emails para o spam, e os testadores são avisados disso. Já foi enviado um convite de teste com sucesso (01/12/2026). O remetente final, com domínio nosso, escolhe-se quando o nome da app estiver decidido: tarefa INU-43.

## 1 de dezembro de 2026 — Auchan e mais valores na base de alimentos (INU-41)

- **Decisão:** os supermercados que a nutricionista marca em cada alimento passam a ser Continente, Pingo Doce, Lidl, Aldi, Mercadona, **Auchan** e Intermarché. Além de energia, proteína, hidratos, gordura e fibra, cada alimento tem, por 100 g, **açúcares** (dos hidratos), **gordura saturada** (da gordura) e **cálcio** (mg). Estes três valores podem ficar **sem valor** quando não se sabem: a tabela do INSA não tem cálcio para todos os alimentos, e "não se sabe" não é o mesmo que 0.
- **Quem:** Inês Nascimento.
- **Porquê:** são valores que a nutricionista acompanha e que vêm nos rótulos e na tabela do INSA; o Auchan é um supermercado onde as pacientes compram.
- **Fora desta decisão:** os totais do plano continuam com energia, proteína, hidratos, gordura e fibra.

## 1 de dezembro de 2026 — tabela do INSA (INU-38)

- **Decisão:** importar **já** a Tabela da Composição de Alimentos (TCA) do INSA, **versão 7.0 (2025)**, sem custos e sem autorização prévia, para a nutricionista calcular os planos. Substitui a condição «confirmar a licença da tabela do INSA antes de a importar» (INU-4).
  - **A fonte é obrigatória e fica visível**, com a versão importada, sempre que os dados do INSA são usados: na base de alimentos do website; na folha do plano, quando o plano tem alimentos do INSA; no ecrã do plano da app, quando o plano tem alimentos do INSA e a app mostra valores nutricionais. Texto: «Fonte: Base de Dados da Composição de Alimentos. Instituto Nacional de Saúde Doutor Ricardo Jorge, I. P.- INSA. v 7.1 - 2026».
  - Planos só com alimentos próprios (`manual`) não mostram a linha do INSA.
  - Alimentos com valores copiados da TCA continuam a ser dados do INSA, mesmo que entrem um a um. A origem de cada alimento fica registada.
  - A nutricionista também pode importar as suas próprias tabelas em Excel como alimentos `manual`.
  - Quando o INSA publicar uma nova versão, a atualização é uma tarefa própria, e a linha da fonte passa a indicar a nova versão.
  - **Pedir confirmação escrita ao INSA mais tarde**, quando o website passar a ser usado por outros profissionais ou o produto for comercializado.
- **Quem:** Inês Nascimento.
- **Verificado a 01/12/2026:** a versão atual é a TCA v7.0 (2025), com 1372 alimentos e 50 componentes ou nutrientes. O download em Excel está disponível desde 20/11/2025, gratuito e sem registo, no site PortFIR (https://portfir.insa.min-saude.pt/). A condição de utilização publicada pelo INSA: ao descarregar, aceita-se que a fonte apareça de forma visível onde os dados forem usados.
- **Porquê:** a tabela é a referência portuguesa, gratuita e publicada para uso com indicação da fonte. Para o uso atual (os planos das pacientes da própria nutricionista), basta indicar a fonte; esperar por uma autorização bloquearia a INU-9 sem necessidade.

## 1 de dezembro de 2026 — segundo passo do login do website (INU-37)

- **Decisão:** o segundo passo do login da nutricionista no website é uma **app autenticadora (TOTP)**, obrigatória: por exemplo Google Authenticator, Microsoft Authenticator, 1Password ou a app Palavras-passe do iPhone. No primeiro acesso, a nutricionista **regista dois autenticadores** (por exemplo, o telemóvel e o 1Password ou o iPad), para não ficar sem acesso se perder um; se perder todos, um dono repõe o fator no painel da Supabase. As **passkeys** ficam para mais tarde, quando deixarem de ser experimentais na Supabase. O **código por email** como segundo passo cai. Sem SMS. O resto mantém-se: a sessão dura **7 dias** no mesmo computador e "Sair" termina-a logo. Substitui "passkey e, em alternativa, código por email" da decisão "Login da nutricionista (website)".
- **Quem:** Inês Nascimento.
- **Verificado a 01/12/2026:** a Supabase Auth não suporta código por email como segundo passo (o MFA oficial é app autenticadora e telemóvel); as passkeys estão em fase experimental; o TOTP está em disponibilidade geral e no plano gratuito; o SMS é um extra pago e precisa de um fornecedor de SMS; não há códigos de recuperação, mas cada conta pode ter até 10 fatores.
- **Porquê:** o TOTP é estável, suportado oficialmente pela Supabase e gratuito. Mantém o segundo passo obrigatório num website com dados de saúde, sem depender de funcionalidades experimentais nem de segurança construída à medida.

## 30 de novembro de 2026 — dois repositórios

- **Decisão:** o projeto passa a ter **dois repositórios**. O `inutri` fica com a app da paciente (Kotlin Multiplatform) e com a **única cópia** dos documentos do produto (CLAUDE.md, decisões, modelo de dados, plano, mockups). O novo **`inutri-web`** (público) fica com o website (React) e a base de dados (`supabase/`). Os dois usam o mesmo Jira (INU), as mesmas regras de merge e o mesmo projeto Supabase de teste. Uma mudança ao modelo de dados é primeiro um pull request no `inutri` (docs/modelo-de-dados.md) e depois a migração no `inutri-web`.
- **Quem:** Olegário Nascimento.
- **Porquê:** app e website num só repositório iam ficar difíceis de manter em poucos dias. A base de dados fica com o website porque é o lado da nutricionista que mais a muda; os documentos ficam num só sítio para não divergirem.

## 30 de novembro de 2026 — conta Cloudflare

- **Decisão:** o website de teste publica-se no **Cloudflare Pages da conta do Olegário**, que já está configurada. O projeto Pages chama-se `inutri` (nome provisório) e liga-se ao repositório do website, `Alcagoita/inutri-web` (separado a 30/11/2026, INU-35), pela integração com o GitHub: publica a partir de `develop` e cria um link de pré-visualização em cada pull request. A Inês entra como membro da conta. Se for preciso, muda-se de conta depois.
- **Quem:** Olegário Nascimento.
- **Porquê:** a conta já existe e o repositório também é dele, por isso a ligação faz-se sem chaves guardadas no repositório. Não há nome nem domínio, e o endereço `pages.dev` não precisa de nenhum dos dois.

## 30 de novembro de 2026 — região da Supabase

- **Decisão:** a Supabase fica na região **West EU (Irlanda)**, em vez de Frankfurt. O projeto de teste já foi criado na Irlanda; o de produção vai para a mesma região.
- **Quem:** Olegário Nascimento.
- **Porquê:** a Irlanda está na UE, por isso os dados de saúde continuam na Europa (RGPD e regra 12 do CLAUDE.md). O projeto já existia nessa região e fica um pouco mais perto de Portugal; Frankfurt não tinha nenhuma vantagem que justificasse recriá-lo.

## 28 de novembro de 2026 — endereço temporário do website

- **Decisão:** enquanto a app não tem nome nem domínio, o website de teste funciona no endereço gratuito do **Cloudflare Pages** (`<projeto>.pages.dev`), ligado ao projeto Supabase de **teste**. Cada pull request tem também um link de pré-visualização próprio. Quando houver nome, compra-se o domínio e liga-se no Cloudflare; o endereço `pages.dev` continua a funcionar.
- **Regras até haver domínio:**
  - O nome "inutri" fica **num só sítio** da configuração (app e website), para mudar numa linha.
  - Os links do login e da palavra-passe (Supabase Auth) aceitam o endereço `pages.dev`; quando houver domínio, acrescenta-se.
  - As passkeys ficam ligadas ao endereço: as de teste no `pages.dev`; voltam a registar-se uma vez no domínio final.
  - Os emails de teste (Brevo) saem de um único endereço verificado; no domínio final verificam-se SPF e DKIM.
  - **Nenhuma paciente real antes do domínio final** (e dos textos legais e acordos de dados).
- **Quem:** Olegário Nascimento.
- **Porquê:** não comprar um domínio antes do nome, sem parar o trabalho: o website é construído e testado online desde o início, no mesmo serviço que vai usar em produção.

## 24 de novembro de 2026 — detalhes para as tarefas

Decididos pelo Olegário Nascimento ao rever as tarefas INU-5 a INU-28. O modelo de dados completo está em [modelo-de-dados.md](modelo-de-dados.md).

- **Unidades:** peso em kg; cintura e anca em cm; massa gorda e massa muscular em **kg ou %**, guardadas com a unidade usada em cada registo. A nutricionista escolhe como os gráficos de cada paciente as mostram, e a conversão usa o peso do mesmo dia (sem peso nesse dia, mostra-se a unidade registada). Dose = medicamento + mg + data.
- **Estados do feedback:** respostas em dias (0–7): *Correu bem* 5–7, *A construir* 3–4, *Ficou para a próxima* 0–2; ao contrário para "comer entre refeições, fora do plano". Respostas de três opções: melhor, meio, pior.
- **Resposta ao feedback:** a nutricionista escreve **uma resposta curta** a cada feedback semanal, que a paciente vê na app. Não é um chat.
- **Guia de compras:** são os **alimentos do plano**, filtrados pelo supermercado escolhido. Cada alimento tem uma secção (fruta, laticínios, …) na base de alimentos.
- **Sugestões por IA na base de alimentos:** **fora da primeira versão.** A nutricionista escreve os valores ou copia-os do rótulo. Sem custos nem serviços extra.
- **Alterar um plano publicado:** cria uma **nova versão**; publicar substitui o que a app mostra, e todas as versões publicadas ficam no histórico. Os planos de uma paciente nunca se sobrepõem.
- **Filtro "plano a terminar":** planos que acabam nos próximos **7 dias**, com uma mensagem para marcar também a próxima consulta.
- **Desativar o acesso:** a paciente deixa de entrar; os dados ficam todos e o acesso pode ser reativado. Apagar dados é um pedido à parte (INU-22).
- **Alojamento do website:** **Cloudflare Pages**. Só guarda os ficheiros do site; os dados ficam na Supabase (UE).

## 24 de novembro de 2026 — arquitetura técnica

Brainstorming de arquitetura com o Olegário Nascimento. Desbloqueia a [INU-5](https://olegarioncnascimento.atlassian.net/browse/INU-5).

### Servidor e base de dados
- **Decisão:** **Supabase**, alojado na região da UE (Frankfurt; **mudado para a Irlanda a 30/11/2026**, ver acima): base de dados PostgreSQL, autenticação, armazenamento de ficheiros e regras de acesso por linha. Dois projetos separados: **teste** (só dados inventados) e **produção**.
- **Quem:** Olegário Nascimento.
- **Porquê:** é o caminho com menos trabalho para uma equipa de duas pessoas: base de dados, login, ficheiros e permissões num só serviço, com os dados guardados na Europa. O PostgreSQL encaixa nos dados (pacientes → planos → refeições → alimentos, medições com data).
- **Notas:** a Supabase é uma empresa americana; os dados ficam na região europeia. Assinar o acordo de tratamento de dados (DPA) da Supabase antes de entrarem dados reais. As regras partilhadas (somas do plano, perguntas do feedback) ficam na base de dados, para a app e o website calcularem igual. Cada paciente pertence a uma profissional nos dados desde o início, a pensar no gestor da equipa.

### Website
- **Decisão:** o website da nutricionista é feito em **React + TypeScript**. A app continua em Kotlin Multiplatform.
- **Quem:** Olegário Nascimento.
- **Porquê:** ferramentas maduras para a folha do plano e para gráficos, biblioteca oficial da Supabase, e comporta-se como um site normal (copiar texto, zoom, leitores de ecrã).
- **Em aberto:** onde fica alojado o website (de preferência na Europa). O website não guarda dados de saúde; vai buscá-los à Supabase.

### Login da nutricionista (website)
- **Decisão:** email e palavra-passe, e depois um segundo passo: **passkey** (impressão digital, Touch ID ou Windows Hello) e, em alternativa, um **código por email**. A sessão dura **7 dias** no mesmo computador; "Sair" termina-a logo.
- **Quem:** Olegário Nascimento.
- **Porquê:** o website tem as fichas clínicas de todas as pacientes, por isso o segundo passo fica; a passkey é mais segura e mais rápida do que um código. Pedir login a cada 30 minutos (como dizia a INU-6) era impraticável.
- **Atualizado a 01/12/2026 (INU-37):** a Supabase Auth não suporta este segundo passo; passou a ser uma app autenticadora (TOTP). Ver a entrada de 1 de dezembro de 2026, no topo.

### Login da paciente (app)
- **Substituída em parte a 01/12/2026 (INU-40):** a palavra-passe define-se e recupera-se na app, sem página web; ver a decisão do topo.
- **Decisão:** login normal com email e palavra-passe. Não há registo na app: só a nutricionista cria contas. Quando cria a conta, a paciente recebe um email a dizer que tem uma conta à espera de palavra-passe, e define-a numa **página web simples**, que só serve para definir e recuperar a palavra-passe. Depois entra na app. A app fica com a sessão aberta e **pede Face ID, impressão digital ou o código do telemóvel** ao abrir.
- **Quem:** Olegário Nascimento.
- **Porquê:** a paciente só entra, sem passos extra; o bloqueio ao abrir protege os dados de saúde se o telemóvel estiver desbloqueado noutras mãos.

### Envio de emails
- **Decisão:** **Brevo** (empresa francesa, dados na UE), ligado à Supabase para convites, recuperação de palavra-passe e códigos. Os emails nunca levam dados de saúde.
- **Quem:** Olegário Nascimento.

### Erros e falhas
- **Decisão:** **Sentry, região da UE**, na app e no website, configurado para nunca enviar dados de saúde nem dados pessoais.
- **Quem:** Olegário Nascimento.

### App sem internet
- **Decisão:** a app **lê sem internet**: o plano, o guia de compras e os documentos ficam guardados no telemóvel, cifrados, e são apagados ao sair da conta. Feedbacks e medições são enviados quando voltar a haver rede.
- **Quem:** Olegário Nascimento.
- **Porquê:** o guia de compras usa-se no supermercado, onde a rede falha muitas vezes.

### Lembretes
- **Decisão:** o lembrete do dia da toma é **marcado no próprio telemóvel** a partir do dia definido no plano (sem notificações enviadas pelo servidor). Há também um **lembrete do feedback semanal**, no dia que a nutricionista define para cada paciente; nesse dia fecha a semana do feedback. Os textos das notificações nunca levam dados de saúde.
- **Quem:** Olegário Nascimento.
- **Porquê:** funciona sem rede e sem passar dados pelos serviços de notificações da Google e da Apple.

### Fim do plano
- **Decisão:** quando o plano chega à data de fim, **deixa de aparecer na app**, que mostra "À espera do teu novo plano". Os planos antigos ficam guardados no website como histórico.
- **Quem:** Olegário Nascimento.

### Código de barras e alimentos
- **Decisão:** um código de barras é um produto concreto e liga-se a um alimento da base de **duas formas**: a nutricionista liga no website os produtos mais comuns; quando a paciente lê um produto desconhecido, ele chega aos reports e a nutricionista liga-o uma vez, ficando a funcionar para todas as pacientes.
- **Quem:** Olegário Nascimento.
- **Porquê:** a base tem alimentos genéricos ("arroz agulha") e o código identifica uma marca e um tamanho; sem esta ligação o leitor não sabe a que refeição o produto pertence.

## 24 de novembro de 2026

### O que entra na primeira versão
- **Decisão:** a primeira versão inclui, além do que foi decidido na INU-2 e na INU-4:
  - **Website:** página de reports, onde chegam os feedbacks semanais, as medições e as perguntas das pacientes; confirmar ou corrigir as medições registadas pelas pacientes; marcar em que supermercados se encontra cada alimento.
  - **App:** registar peso e medidas; guia de compras por supermercado; leitor de código de barras que diz se o produto está no guia e em que refeição do plano entra.
- **Fica para a fase seguinte:** diário alimentar com fotos e kcal estimadas por IA; gestor da equipa no website (convidar outras nutricionistas ou administradores).
- **Quem:** Inês Nascimento.
- **Porquê:** os reports e as medições pela paciente fecham o ciclo entre a app e o website. O guia de compras e o código de barras ajudam a paciente a seguir o plano no dia a dia. O diário com IA precisa de um serviço de IA alojado na Europa e tem mais riscos e custos, por isso espera.
- **Para confirmar antes de construir:** licença da tabela do INSA; uso da base Open Food Facts (licença ODbL) para identificar os produtos pelo código de barras.

## 23 de novembro de 2026

### Perguntas do feedback semanal
- **Decisão:** o feedback semanal tem estas perguntas fixas. Os comportamentos vêm primeiro; o peso e o perímetro abdominal vêm no fim, são opcionais e aparecem já preenchidos se a paciente os registou nessa semana.
- **Comuns aos dois grupos:**
  1. Fome/apetite: baixo · equilibrado · alto
  2. Energia: baixa · média · boa
  3. Sono: mal · razoável · bem
  4. Água ao longo do dia: dias em que conseguiu (0–7)
  5. Atividade física: dias com pelo menos 30 minutos (0–7)
  6. Adesão ao plano: dias em que seguiu o plano (0–7)
  7. Principal dificuldade desta semana (texto livre)
  8. O que correu bem? (texto livre)
  9. O que quero melhorar na próxima semana? (texto livre)
  10. Peso e perímetro da cintura (opcionais; "perímetro abdominal" até 16/12/2026, INU-115)
  11. Queres dizer alguma coisa à Inês? (texto livre)
- **Só para o grupo com GLP-1:**
  - Proteína de acordo com o plano: dias em que conseguiu (0–7)
  - Sintomas que sentiste com frequência esta semana (escolher os que se aplicam): náuseas · vómitos · enfartamento · obstipação · diarreia · refluxo · nenhum destes. Serve só para a nutricionista ajustar o plano; a app não dá nenhum conselho sobre sintomas.
- **Só para o grupo sem GLP-1:**
  - Comer entre refeições, fora do plano: dias (0–7)
  - Houve momentos em que comeste por stress ou cansaço? nunca · às vezes · várias vezes
- **Quem:** Inês Nascimento.
- **Porquê:** desloca a atenção da paciente de "quanto perdi esta semana?" para "que comportamentos estou a conseguir manter?". As respostas em dias permitem mostrar tendências ("Mantiveste 4 dias, mais 1 do que na semana passada").

### Medidas registadas
- **Decisão:** além do peso e dos perímetros (cintura/perímetro abdominal e anca), registam-se a **massa gorda** e a **massa muscular**.
- **Quem:** Inês Nascimento.
- **Porquê:** a evolução da composição corporal diz mais do que o peso sozinho.

### Formato do plano
- **Decisão:** o plano é um **dia tipo** (refeições e quantidades), não um plano diferente para cada dia da semana.
- **Quem:** Inês Nascimento.
- **Porquê:** é como os planos já são feitos e é mais simples para a paciente seguir.

### Supermercados no guia de compras
- **Decisão:** é a nutricionista que marca, no website, em que supermercados encontra cada alimento. O guia de compras da app mostra só os alimentos marcados para o supermercado escolhido pela paciente.
- **Quem:** Inês Nascimento.
- **Porquê:** os supermercados não publicam as listas de produtos de forma aberta, e a marcação feita à mão é fiável.
- **Nota:** o âmbito do guia de compras (primeira versão ou fase seguinte) ainda não está decidido.

### Sem tarefas de decisão no quadro
- **Decisão:** as decisões saem de brainstorming e ficam registadas neste ficheiro. O quadro do Jira só tem tarefas de execução.
- **Quem:** Inês Nascimento.
- **Porquê:** o quadro deve mostrar o trabalho que vai ser construído, não discussões.

### Folha do plano, base de alimentos, ficha clínica e doses na app (INU-4)
- **Decisão:** entram na primeira versão a folha de cálculo do plano, a base de alimentos (a partir da tabela do INSA, editável e com alimentos adicionados à mão), a ficha clínica privada por paciente e as doses de medicação visíveis na app.
- **Quem:** Inês Nascimento.
- **Condição:** confirmar a licença da tabela do INSA antes de a importar. *(Substituída a 01/12/2026: importar já, com a fonte visível; ver «tabela do INSA (INU-38)».)*
- **Detalhe:** [INU-4](https://olegarioncnascimento.atlassian.net/browse/INU-4).

### Identidade visual e tom do feedback (INU-3)
- **Decisão:** paleta inspirada na melancia e feedback semanal com curiosidade, não julgamento.
- **Quem:** Inês Nascimento.
- **Detalhe:** secção "Brand and tone" do [CLAUDE.md](../CLAUDE.md) e [INU-3](https://olegarioncnascimento.atlassian.net/browse/INU-3).

### Website para a nutricionista e primeira versão (INU-2)
- **Decisão:** a parte da nutricionista é um website, ligado à app por um servidor comum que guarda os dados de saúde na Europa.
- **Quem:** Inês Nascimento.
- **Detalhe:** [INU-2](https://olegarioncnascimento.atlassian.net/browse/INU-2).
