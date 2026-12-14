# inutri — plano de implementação (primeira versão)

A ordem em que as tarefas se constroem, que **não é a ordem dos números**. Cada tarefa só começa quando as tarefas de que depende estão integradas em `develop`. As dependências vêm do campo **Depende de** de cada tarefa no Jira; se mudarem lá, atualiza-se aqui.

Feito a 24/11/2026. Base: [modelo-de-dados.md](modelo-de-dados.md), [decisoes.md](decisoes.md).

## Antes de tudo (fora do código, pelos donos)

Nada disto bloqueia a fase 1, mas cada item bloqueia uma tarefa mais à frente.

| O quê | Quem | Bloqueia |
|---|---|---|
| Guardar o mockup no repositório (`docs/mockup/`) ou partilhá-lo com o Olegário | Inês | Todos os ecrãs (fase 3 em diante) nas sessões do Olegário |
| ~~Escolher o segundo passo do login da nutricionista~~ **Feito a 01/12/2026:** app autenticadora (TOTP), ver [decisoes.md](decisoes.md) | Inês | — |
| ~~Confirmar a licença da tabela do INSA~~ **Feito a 01/12/2026:** importar já a TCA v7.0 (2025), com a fonte visível onde os dados do INSA aparecem; pedir confirmação escrita ao INSA mais tarde, quando o website for usado por outros profissionais ou o produto for comercializado. Ver [decisoes.md](decisoes.md) | Inês | — |
| Confirmar a licença da Open Food Facts (ODbL) | qualquer dono | INU-21 |
| Contas: Supabase, Brevo, Sentry, Cloudflare (planos gratuitos) | Olegário | INU-23, INU-24, INU-28, INU-5 |
| Textos legais, prazo de conservação, avaliação de impacto (jurista) | donos | Dados reais (fase final) |
| Acordos de tratamento de dados (DPA) da Supabase e da Brevo | donos | Dados reais (fase final) |

## Fases

Onde se constrói: as tarefas da **app** no repositório `inutri`; as do **website** e da **base de dados** (INU-23, INU-24, INU-33, e todas as "Website: …") no `inutri-web`. A INU-5 tem uma parte em cada um.


Dentro de cada fase, as tarefas podem correr **ao mesmo tempo**, cada uma no seu branch e no seu pull request.

| Fase | Tarefas | O que fica a funcionar |
|---|---|---|
| **1. Base de dados** | [INU-23](https://olegarioncnascimento.atlassian.net/browse/INU-23) Supabase, modelo de dados e regras de acesso | Projetos de teste e produção na UE, todas as tabelas e regras, com testes |
| **2. Esqueleto** | [INU-5](https://olegarioncnascimento.atlassian.net/browse/INU-5) website e app a arrancar · [INU-24](https://olegarioncnascimento.atlassian.net/browse/INU-24) emails do convite e da recuperação (com código) | Website no Cloudflare e app em Android/iOS ligados à Supabase; checks a testar app, website e base de dados |
| **3. Entrar** | [INU-6](https://olegarioncnascimento.atlassian.net/browse/INU-6) login da nutricionista · [INU-15](https://olegarioncnascimento.atlassian.net/browse/INU-15) login da paciente · [INU-9](https://olegarioncnascimento.atlassian.net/browse/INU-9) base de alimentos · [INU-28](https://olegarioncnascimento.atlassian.net/browse/INU-28) Sentry | As duas pessoas entram; a base de alimentos existe |
| **4. Pacientes** | [INU-7](https://olegarioncnascimento.atlassian.net/browse/INU-7) lista, criar paciente e convite · [INU-17](https://olegarioncnascimento.atlassian.net/browse/INU-17) feedback semanal na app · [INU-22](https://olegarioncnascimento.atlassian.net/browse/INU-22) consentimento · [INU-27](https://olegarioncnascimento.atlassian.net/browse/INU-27) ligar códigos de barras | A nutricionista cria pacientes e, se quiser, convida-as para a app (INU-48); a paciente dá consentimento e envia feedback |
| **5. Página da paciente** | [INU-8](https://olegarioncnascimento.atlassian.net/browse/INU-8) página com separadores | A nutricionista abre cada paciente |
| **6. Trabalho da nutricionista** | [INU-10](https://olegarioncnascimento.atlassian.net/browse/INU-10) folha do plano · [INU-11](https://olegarioncnascimento.atlassian.net/browse/INU-11) ficha clínica · [INU-12](https://olegarioncnascimento.atlassian.net/browse/INU-12) documentos · [INU-13](https://olegarioncnascimento.atlassian.net/browse/INU-13) medições e doses · [INU-14](https://olegarioncnascimento.atlassian.net/browse/INU-14) reports · [INU-74](https://olegarioncnascimento.atlassian.net/browse/INU-74) categoria dos documentos (documento, receita, ferramenta) · [INU-82](https://olegarioncnascimento.atlassian.net/browse/INU-82) plano da paciente · [INU-83](https://olegarioncnascimento.atlassian.net/browse/INU-83) PDF do plano · [INU-112](https://olegarioncnascimento.atlassian.net/browse/INU-112) lista de compras | O website está completo |
| **7. App da paciente** | [INU-16](https://olegarioncnascimento.atlassian.net/browse/INU-16) início, plano e documentos · [INU-18](https://olegarioncnascimento.atlassian.net/browse/INU-18) evolução e medições · [INU-19](https://olegarioncnascimento.atlassian.net/browse/INU-19) lembrete da toma · [INU-26](https://olegarioncnascimento.atlassian.net/browse/INU-26) lembrete do feedback · [INU-75](https://olegarioncnascimento.atlassian.net/browse/INU-75) separadores Início, Nutrição, Progresso e Hábitos · [INU-84](https://olegarioncnascimento.atlassian.net/browse/INU-84) plano da paciente na app | A paciente vê o plano, as receitas, as ferramentas e o progresso, e recebe lembretes |
| **8. Compras** | [INU-20](https://olegarioncnascimento.atlassian.net/browse/INU-20) guia de compras | Lista por grupos de alimentos, com sugestões por supermercado |
| **9. Fecho** | [INU-21](https://olegarioncnascimento.atlassian.net/browse/INU-21) código de barras · [INU-25](https://olegarioncnascimento.atlassian.net/browse/INU-25) leitura sem internet | A app completa da primeira versão |

**Separadores da app (INU-70, 04/12/2026).** A maqueta ([INU-71](https://olegarioncnascimento.atlassian.net/browse/INU-71)) e o modelo de dados da categoria dos documentos ([INU-72](https://olegarioncnascimento.atlassian.net/browse/INU-72)) não dependem de nada além da decisão e podem começar já. A migração ([INU-73](https://olegarioncnascimento.atlassian.net/browse/INU-73)) vem depois da INU-72. O website ([INU-74](https://olegarioncnascimento.atlassian.net/browse/INU-74)) entra na fase 6, depois da INU-12 e da INU-73. A app ([INU-75](https://olegarioncnascimento.atlassian.net/browse/INU-75)) entra na fase 7, depois das INU-16, INU-18, INU-19, INU-71 e INU-73.

**Consultas e objetivos (INU-89, 07/12/2026).** A decisão e o modelo de dados ([INU-89](https://olegarioncnascimento.atlassian.net/browse/INU-89)) não dependem de nada. A migração ([INU-90](https://olegarioncnascimento.atlassian.net/browse/INU-90)) vem depois da INU-89. O website ([INU-91](https://olegarioncnascimento.atlassian.net/browse/INU-91), separador "Consultas") entra na fase 6, depois da INU-11 e da INU-90. A app ([INU-92](https://olegarioncnascimento.atlassian.net/browse/INU-92), "Os teus objetivos" no separador Hábitos) entra na fase 7, depois da INU-75 e da INU-90.

**Cálculos antes do plano, peso inicial e peso objetivo (INU-86, 07/12/2026).** O website ([INU-85](https://olegarioncnascimento.atlassian.net/browse/INU-85): separador "Cálculos" e metas no topo da folha do plano) só usa dados que já existem e entra na fase 6, depois da INU-78 e da INU-10. A migração ([INU-87](https://olegarioncnascimento.atlassian.net/browse/INU-87): peso inicial e peso objetivo na ficha clínica) vem depois da INU-86. O website ([INU-88](https://olegarioncnascimento.atlassian.net/browse/INU-88): os dois pesos e a janela do peso ideal e ajustado na ficha clínica) vem depois das INU-87, INU-11 e INU-78.

**Plano da paciente (INU-79, 07/12/2026).** O modelo de dados ([INU-80](https://olegarioncnascimento.atlassian.net/browse/INU-80)) começa depois desta decisão; a migração ([INU-81](https://olegarioncnascimento.atlassian.net/browse/INU-81)) vem depois da INU-80. O website ([INU-82](https://olegarioncnascimento.atlassian.net/browse/INU-82), janela "Plano da paciente") entra na fase 6, depois da INU-10 e da INU-81; o PDF com o design do modelo ([INU-83](https://olegarioncnascimento.atlassian.net/browse/INU-83)) vem depois da INU-82 e da INU-52. A app ([INU-84](https://olegarioncnascimento.atlassian.net/browse/INU-84)) entra na fase 7, depois da INU-16 e da INU-81, e fica no separador Nutrição se a INU-75 já tiver entrado.

**Agenda e marcações (INU-93, 08/12/2026).** A decisão e o modelo de dados ([INU-93](https://olegarioncnascimento.atlassian.net/browse/INU-93)) não dependem de nada. A migração ([INU-94](https://olegarioncnascimento.atlassian.net/browse/INU-94)) vem depois da INU-93. Depois, por fases: 1. a agenda no website ([INU-95](https://olegarioncnascimento.atlassian.net/browse/INU-95)), depois da INU-94; 2. as marcações pela app ([INU-96](https://olegarioncnascimento.atlassian.net/browse/INU-96)), depois da INU-95 e da INU-75; 3. a lista de espera ([INU-97](https://olegarioncnascimento.atlassian.net/browse/INU-97)) e 4. a página pública ([INU-98](https://olegarioncnascimento.atlassian.net/browse/INU-98)), ambas depois da INU-96. A INU-96 e a INU-97 têm um pull request em cada repositório.

**Anamnese e questionário antes da primeira consulta (INU-100, 10/12/2026).** A decisão e o modelo de dados ([INU-100](https://olegarioncnascimento.atlassian.net/browse/INU-100)) não dependem de nada. A migração ([INU-101](https://olegarioncnascimento.atlassian.net/browse/INU-101)) vem depois da INU-100. O website: a anamnese na ficha clínica ([INU-102](https://olegarioncnascimento.atlassian.net/browse/INU-102)) depois da INU-101; o questionário por email e a página do link ([INU-103](https://olegarioncnascimento.atlassian.net/browse/INU-103)) depois das INU-101, INU-102 e INU-59; o dia habitual na folha do plano e a revisão rápida nas consultas ([INU-105](https://olegarioncnascimento.atlassian.net/browse/INU-105)) depois das INU-102, INU-82 e INU-91. A app ([INU-104](https://olegarioncnascimento.atlassian.net/browse/INU-104), questionário) entra na fase 7, depois da INU-101 e da INU-75.

**Guia de compras por grupos de alimentos (INU-110, 13/12/2026).** A decisão e o modelo de dados ([INU-110](https://olegarioncnascimento.atlassian.net/browse/INU-110)) não dependem de nada. A migração ([INU-111](https://olegarioncnascimento.atlassian.net/browse/INU-111)) vem depois da INU-110. O website ([INU-112](https://olegarioncnascimento.atlassian.net/browse/INU-112): grupos na base de alimentos e janela "Lista de compras") entra na fase 6, depois da INU-111 e da INU-82. A app fica nas fases 8 e 9: o guia de compras ([INU-20](https://olegarioncnascimento.atlassian.net/browse/INU-20)) depois da INU-112 e da INU-75; o leitor de código de barras ([INU-21](https://olegarioncnascimento.atlassian.net/browse/INU-21)) depois da INU-20 e da INU-27.

**Caminho crítico** (a sequência mais longa, que define o tempo total): INU-23 → INU-5 → INU-6 → INU-7 → INU-8 → INU-10 → INU-82 → INU-112 → INU-20 → INU-25. Atrasar uma destas atrasa tudo; as outras têm folga.

## Dependências

```mermaid
flowchart LR
  23[INU-23 Supabase] --> 5[INU-5 Esqueleto]
  23 --> 24[INU-24 Emails]
  5 --> 6[INU-6 Login web]
  24 --> 6
  5 --> 15[INU-15 Login app]
  24 --> 15
  5 --> 9[INU-9 Alimentos]
  5 --> 28[INU-28 Sentry]
  6 --> 7[INU-7 Pacientes]
  24 --> 7
  15 --> 17[INU-17 Feedback]
  15 --> 22[INU-22 Consentimento]
  6 --> 22
  9 --> 27[INU-27 Códigos de barras]
  7 --> 8[INU-8 Página da paciente]
  8 --> 10[INU-10 Plano]
  9 --> 10
  8 --> 11[INU-11 Ficha clínica]
  8 --> 12[INU-12 Documentos]
  8 --> 13[INU-13 Medições]
  8 --> 14[INU-14 Reports]
  15 --> 16[INU-16 App: plano]
  10 --> 16
  12 --> 16
  15 --> 18[INU-18 App: evolução]
  13 --> 18
  15 --> 19[INU-19 Lembrete toma]
  10 --> 19
  17 --> 26[INU-26 Lembrete feedback]
  10 --> 26
  112[INU-112 Website: lista de compras] --> 20[INU-20 Compras]
  75 --> 20
  20 --> 21[INU-21 Leitor]
  27 --> 21
  16 --> 25[INU-25 Sem internet]
  20 --> 25
  72[INU-72 Categoria: modelo] --> 73[INU-73 Categoria: migração]
  12 --> 74[INU-74 Website: categoria]
  73 --> 74
  16 --> 75[INU-75 App: separadores]
  18 --> 75
  19 --> 75
  71[INU-71 Maqueta: separadores] --> 75
  78[INU-78 Website: necessidades] --> 85[INU-85 Website: cálculos e metas]
  10 --> 85
  86[INU-86 Cálculos: modelo] --> 87[INU-87 Pesos: migração]
  87 --> 88[INU-88 Website: pesos na ficha]
  11 --> 88
  78 --> 88
  73 --> 75
  89[INU-89 Consultas: modelo] --> 90[INU-90 Consultas: migração]
  11 --> 91[INU-91 Website: Consultas]
  90 --> 91
  75 --> 92[INU-92 App: objetivos]
  90 --> 92

  79[INU-79 Plano da paciente: decisão] --> 80[INU-80 Plano da paciente: modelo]
  80 --> 81[INU-81 Plano da paciente: migração]
  10 --> 82[INU-82 Website: plano da paciente]
  81 --> 82
  82 --> 83[INU-83 Website: PDF do plano]
  52[INU-52 Imprimir / PDF] --> 83
  16 --> 84[INU-84 App: plano da paciente]
  81 --> 84

  93[INU-93 Agenda: modelo] --> 94[INU-94 Agenda: migração]
  94 --> 95[INU-95 Website: agenda]
  95 --> 96[INU-96 Marcações pela app]
  75 --> 96
  96 --> 97[INU-97 Lista de espera]
  96 --> 98[INU-98 Página pública]

  100[INU-100 Anamnese: modelo] --> 101[INU-101 Anamnese: migração]
  101 --> 102[INU-102 Website: anamnese]
  101 --> 103[INU-103 Website: questionário por email]
  102 --> 103
  59[INU-59 Website: consentimento por email] --> 103
  101 --> 104[INU-104 App: questionário]
  75 --> 104
  102 --> 105[INU-105 Website: dia habitual e revisão]
  82 --> 105
  91 --> 105

  110[INU-110 Guia de compras: modelo] --> 111[INU-111 Guia de compras: migração]
  111 --> 112
  82 --> 112
```

## Duas pessoas, duas linhas

Sugestão para trabalharem em paralelo sem se bloquearem (cada um escolhe a sua):

- **Linha website:** INU-6 → INU-9 → INU-7 → INU-27 → INU-8 → INU-10 → INU-13 → INU-12 → INU-11 → INU-14 → INU-111 → INU-112.
- **Linha app e servidor:** INU-23 → INU-5 → INU-24 → INU-28 → INU-15 → INU-17 → INU-22 → (espera pela INU-10) INU-19 → INU-26 → INU-16 → INU-18 → INU-20 → INU-21 → INU-25.

A linha app espera pela linha website na fase 6 (INU-10, INU-12, INU-13) e na fase 8 (INU-112). Enquanto espera, adianta INU-17, INU-22 e INU-28.

## Antes de entrarem dados reais

A primeira versão só recebe pacientes reais quando:
- INU-22 (consentimento) está feita, com os textos do jurista;
- os acordos de tratamento de dados da Supabase e da Brevo estão assinados;
- o projeto Supabase de produção tem cópias de segurança testadas (INU-23);
- o Sentry está ligado e filtra dados pessoais (INU-28).

## Ainda sem tarefa

Trabalho que vai ser preciso e ainda não tem tarefa no Jira:
- **Publicar a app para teste** (TestFlight e teste interno do Google Play), com as contas Apple Developer (99 USD/ano) e Google Play (25 USD, uma vez), pagas pelos donos.
- **Passar para produção:** website no domínio final, app a apontar para o projeto Supabase de produção.
- **Nome da app**, ainda por decidir.
- **Passos e desafios de atividade física** (depois da primeira versão, INU-65): ler os passos pelo Health Connect e pelo Apple Health; metas diárias e desafios semanais por nível, definidos pela nutricionista; o resultado do desafio no feedback semanal, em "o que estás a manter", nos reports e na evolução. A decidir em detalhe quando chegar a vez.
- **Diário alimentar na app** (depois da primeira versão, INU-70): no separador Hábitos, ativado pela nutricionista só para quem precisa, com o atalho "Registar refeição" no Início; a refeição, a fome antes e depois, onde e com quem; sem "bom" ou "mau", sem vermelho e sem pontuações; calorias, se houver, só no website; estimativa por IA, se existir, num serviço na Europa e no consentimento.
- **"Perguntar à nutricionista"** (depois da primeira versão, INU-70): um botão no Início, com o prazo de resposta escolhido pela nutricionista e o aviso "Em caso de urgência ou sobre a medicação, fala com o teu médico". Até lá, as perguntas chegam no fim do feedback semanal.
- **Receitas com ingredientes e passos e ferramentas interativas** (depois da primeira versão, INU-70): receitas ligadas ao plano ("Ideias para este lanche") e ao guia de compras ("Pôr os ingredientes no guia de compras"); ferramentas cujas respostas chegam aos reports.
