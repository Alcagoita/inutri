# inutri — visão do produto

Conclusões da configuração do projeto (22 de novembro de 2026), para toda a equipa que vai trabalhar na inutri. As decisões são tomadas em brainstorming e ficam registadas em [decisoes.md](decisoes.md); este ficheiro resume-as.

## O que é
Uma ferramenta de acompanhamento nutricional para pacientes em perda de peso, **com ou sem** terapêutica com agonistas de GLP-1.

Tem duas partes:

**Parte do profissional** (website, para o nutricionista)
- Uma **agenda** como página inicial: as consultas do dia e da semana, os tipos de consulta, os locais e as marcações (INU-93).
- Criar o plano de cada paciente, sempre feito à medida.
- Colocar documentos e ferramentas de apoio numa biblioteca (cada um carregado uma só vez) e escolher quais dá a cada paciente.
- Registar peso, perímetros e, para quem faz GLP-1, as doses e as datas.
- Ver gráficos de evolução e cruzar, ao longo do tempo, as doses de GLP-1 com a perda de peso e os perímetros.
- Receber os feedbacks semanais e os reports dos pacientes.
- Fazer a **anamnese** de cada paciente na ficha clínica privada, por secções, com o **dia alimentar habitual** por refeição; pedir à paciente um **questionário antes da primeira consulta** (na app ou por um link no email) e ver o dia habitual ao lado do plano (INU-100).

**App do paciente** (telemóvel), com quatro separadores: **Início · Nutrição · Progresso · Hábitos** (INU-70)
- **Nutrição**, o que o profissional lhe dá, só para ler: o plano, as receitas, o guia de compras e os documentos de apoio.
- **Hábitos**, o que o paciente faz e regista: o que está a manter (do feedback semanal) e as ferramentas que o profissional escolheu para si.
- **Progresso**, os resultados ao longo do tempo: gráficos, medições e doses.
- Preencher o feedback semanal e os reports do plano.
- Receber um alerta no dia da toma da medicação (pacientes com GLP-1).
- Pedir uma consulta num horário aberto pelo profissional, ver as suas marcações e entrar na lista de espera (INU-93).
- Preencher o questionário antes da primeira consulta, quando o profissional o pede; envia as respostas e não volta a ver a anamnese (INU-100).

## Promessas (o que a torna diferente)
1. **Só o profissional cria ou altera o plano.** O paciente consulta, nunca altera.
2. **Cada plano é construído à mão, para um paciente.** Sempre diferente de paciente para paciente; nunca gerado ou copiado automaticamente.
3. **Só o profissional coloca documentos e ferramentas de apoio.**
4. **Nenhuma recomendação médica.** A app regista as doses de GLP-1 indicadas pelo profissional e lembra o dia da toma, e mais nada.

Uma mudança que quebre uma promessa precisa primeiro de uma decisão de um dos donos, registada em [decisoes.md](decisoes.md).

## Factos base
1. Cada paciente tem um só profissional.
2. Um plano tem início e fim; o paciente segue um plano de cada vez.
3. O feedback é semanal, com perguntas fixas para cada grupo.
4. As perguntas do feedback são diferentes para quem faz GLP-1.
5. O profissional regista se o paciente faz GLP-1, e isso muda o plano, não só as perguntas.
6. As doses de GLP-1 são registadas pelo profissional, com data, para cruzar com a evolução do peso e dos perímetros.
7. Peso, perímetros e medicação são dados de saúde: a categoria mais sensível de dados pessoais (RGPD).

## O que nunca se faz
- Usar dados reais de pacientes em testes, exemplos ou capturas de ecrã.
- Dar conselhos médicos ou de dose na app.
- Enviar dados de saúde para serviços fora da Europa.

## Primeira versão
Decidida pela Inês (INU-2, INU-4 e brainstorming de 24/11/2026, ver [decisoes.md](decisoes.md)). Tarefas de execução: INU-5 a INU-28. O website e a app ligam-se por um servidor comum, que guarda os dados de saúde na Europa.
- **Website:** login com verificação em dois passos; lista de pacientes, criar paciente e, à parte e só se a nutricionista quiser, convidar para a app; página de cada paciente (resumo e evolução, plano, documentos, ficha clínica privada); base de alimentos (tabela INSA, edição, alimentos à mão, grupos de alimentos, supermercados); plano como dia tipo em folha de cálculo, para imprimir ou guardar em PDF; medições (peso, cintura, anca, massa gorda, massa muscular) e doses de GLP-1 com gráficos; biblioteca de documentos de apoio, escolhidos para cada paciente (INU-61); reports com os feedbacks, as medições das pacientes e as perguntas.
- **App da paciente:** login e recuperação da palavra-passe; quatro separadores, **Início · Nutrição · Progresso · Hábitos** (INU-70); na Nutrição, o plano, as receitas, o guia de compras por grupos de alimentos e os documentos de apoio escolhidos para ela (só leitura); nos Hábitos, o que está a manter e as ferramentas escolhidas para ela; no Progresso, a evolução com as doses e o registo de medições; feedback semanal; lembrete no dia da toma; leitor de código de barras.
- **Plano da paciente** (INU-79): a folha do plano tem duas partes. Os **cálculos** (alimentos, gramas e somas) são só da nutricionista. Ao lado, o **plano da paciente** parte dos cálculos e é editável: hora de cada refeição, a quantidade antes do alimento ("100 g de peito de frango") e liberdade para escrever, por exemplo, "100 g de carne, peixe ou 2 ovos". A app e o PDF mostram só o plano da paciente, nunca os cálculos nem valores por alimento; os valores por refeição aparecem por omissão e a nutricionista pode retirá-los. O PDF segue o modelo "Plano alimentar" ([mockup/Plano-PDF.pptx](mockup/Plano-PDF.pptx)), com a cédula, o telefone e o email da nutricionista no rodapé.
- **Guia de compras por grupos de alimentos** (INU-110): a lista de compras do plano tem um bloco por grupo (proteína, laticínios, fruta, hortícolas, cereais e tubérculos, leguminosas, gorduras, bebidas, outros), com a quantidade por dia e para a semana. Parte dos cálculos, em gramas, e a nutricionista edita-a numa janela ao lado, por exemplo "Fruta: maçã, pera, laranja, kiwi… à tua escolha"; publica-se com o plano. Na app, os alimentos e produtos que a nutricionista marcou no supermercado escolhido aparecem como sugestões em cada grupo, e o leitor de código de barras diz a que grupo o produto pertence e se esse grupo está na lista.
- **Receitas e ferramentas** são documentos da biblioteca com uma categoria (documento, receita ou ferramenta), escolhidos pela nutricionista para cada paciente (INU-70). Na app diz-se "Ferramentas", nunca "coaching". Uma ficha de registo alimentar em PDF pode ser dada como ferramenta antes de existir o diário.
- **Agenda e marcações** (INU-93, por fases): a agenda é a página inicial do website (dia e semana), com tipos de consulta (nome, duração, preço só informativo) e locais (presencial ou online, com o link da sala colado pela nutricionista); marcações à mão para qualquer paciente, ligadas às Consultas; horários abertos onde as pacientes com app pedem uma marcação, que a nutricionista aprova ou recusa; lista de espera para uma consulta mais cedo; e uma página pública só com as vagas, para quem não tem a app pedir uma consulta. Avisos na app e por email, sem dados de saúde e sem notificações push.
- **Anamnese e questionário antes da primeira consulta** (INU-100): a ficha clínica passa a ter a anamnese por secções (história clínica, medicação e suplementos, alergias e intolerâncias, história do peso, hábitos alimentares, dia alimentar habitual, estilo de vida, sintomas digestivos, saúde da mulher, motivação e objetivos), cada uma com a data da última alteração, em vez dos campos de texto livre. A paciente pode preencher uma parte antes da primeira consulta, na app ou por um link no email (depois de aceitar o consentimento); as respostas aparecem na anamnese, editáveis e marcadas "Preenchido pela paciente em <data>". O dia alimentar habitual aparece num painel na folha do plano, e cada consulta seguinte tem uma revisão rápida "O que mudou desde a última consulta?". A anamnese é privada: a paciente nunca a lê.
- **Nos dois:** consentimento e privacidade antes de entrarem dados reais.
- **O website funciona sem a app** (INU-48): a nutricionista acompanha cada paciente por inteiro no website, tenha ela a app ou não. Só o que vem da paciente (feedback, medições registadas por ela, lembretes) precisa da app.
- **Fica para depois:** diário alimentar nos Hábitos, ativado pela nutricionista só para quem precisa, com o atalho "Registar refeição" no Início, sem "bom" ou "mau" e com as calorias (se houver, estimadas por IA num serviço na Europa) só no website (INU-70); botão "Perguntar à nutricionista" no Início, com o prazo de resposta e o aviso para falar com o médico em caso de urgência ou sobre a medicação, em vez de um chat (INU-70); receitas com ingredientes e passos ligadas ao plano e ao guia de compras, e ferramentas interativas com respostas nos reports (INU-70); passos e desafios de atividade física (INU-65); gestor da equipa no website.

## Marca e tom
Decidido em [INU-3](https://olegarioncnascimento.atlassian.net/browse/INU-3). O nome da app ainda está em aberto.
- **Cores inspiradas na melancia:** verde casca, verde lima (só destaques), verde claro e salmão, com creme, semente (texto), amarelo mel e salmão claro como cores de apoio. Os códigos estão em [CLAUDE.md](../CLAUDE.md).
- **Feedback semanal com curiosidade, não julgamento:** três estados sem vermelho (*Correu bem*, *A construir*, *Ficou para a próxima*), os comportamentos mantidos antes do peso, e cada paciente comparado só consigo próprio.

## Tecnologia e forma de trabalhar
- **App:** Kotlin Multiplatform, para Android e iPhone. Lê sem internet; pede Face ID ou impressão digital ao abrir.
- **Website:** React + TypeScript.
- **Servidor e base de dados:** Supabase na UE (Irlanda), com um projeto de teste e outro de produção. Emails pela Brevo (UE); erros pelo Sentry (UE). Detalhe em [decisoes.md](decisoes.md), "arquitetura técnica".
- **Código:** dois repositórios públicos. App e documentos: https://github.com/Alcagoita/inutri. Website e base de dados: https://github.com/Alcagoita/inutri-web.
- **Tarefas:** Jira, projeto **INU**, num quadro com quatro colunas: To do, In development, Testing, Done.
- Cada mudança nasce de uma tarefa, vai num branch com o nome da tarefa (`INU-12-…`) e chega por pull request a `develop`. As verificações têm de passar, o outro dono aprova, e qualquer um dos dois decide quando entra.
- As regras completas para a IA estão em [CLAUDE.md](../CLAUDE.md).

## Em aberto
- **Nome da app e da marca.** Ainda por decidir em brainstorming.
- **Equipa:** dois donos com o mesmo poder de decisão, Olegário e Inês. Qualquer um decide em brainstorming; cada mudança precisa da aprovação do outro. O quadro do Jira só tem tarefas de execução.
