# Mockup do website e da app

Ecrãs de referência para as tarefas da primeira versão (INU-5 a INU-28). Mostram o que se constrói, com a marca e o tom do [CLAUDE.md](../../CLAUDE.md). Não são especificação: em caso de dúvida, a tarefa no Jira e o [docs/decisoes.md](../decisoes.md) mandam.

- **Versão interativa:** https://claude.ai/artifact/QZmrX7SCdgCPgEbhKPdwFi (privada; se não abrir, pedir à Inês).
- **Estes ficheiros** são a fonte dos ecrãs (`.dc.html`) e a disposição do quadro (`canvas.json`). Precisam do visualizador do artifact para mostrar os dados de exemplo; abertos sozinhos no browser, aparecem sem eles.
- **Dados:** todos inventados («Ana Martins», emails `@exemplo.pt`, códigos de barras, valores). Nunca usar dados reais de pacientes aqui.
- **Nome:** «inutri» é provisório até se decidir o nome da app.

## Ecrãs e tarefas

### Website da nutricionista
| Ecrã | Ficheiro | Tarefas |
|---|---|---|
| Entrar (código da app autenticadora) | `Site-Login.dc.html` | INU-6 |
| Pacientes | `Site-Pacientes.dc.html` | INU-7 |
| Gestor de utilizadores (só as contas da app) | `Site-Utilizadores.dc.html` | INU-7 |
| Resumo da paciente, evolução e registos | `Main.dc.html` | INU-8, INU-12, INU-13 |
| Folha do plano (dia tipo) | `Site-Plano.dc.html` | INU-10 |
| Base de alimentos e códigos de barras | `Site-Alimentos.dc.html` | INU-9, INU-27 |
| Ficha clínica (privada) | `Site-Ficha.dc.html` | INU-11 |
| Reports da app | `Site-Reports.dc.html` | INU-14, INU-27 |
| PDF do plano ("Plano alimentar": capa, "O teu dia", nota; as páginas fixas são documentos de apoio) | `Plano-PDF.pptx` | INU-83 |

### App da paciente
| Ecrã | Ficheiro | Tarefas |
|---|---|---|
| Entrar | `App-Login.dc.html` | INU-15 |
| Consentimento no primeiro acesso | `App-Consentimento.dc.html` | INU-22 |
| Início | `App-Inicio.dc.html` | INU-16, INU-19 |
| Feedback semanal (grupo com GLP-1) | `App-Feedback.dc.html` | INU-17 |
| Nutrição: plano, receitas, guia de compras e documentos de apoio | `App-Nutricao.dc.html` | INU-16, INU-75 |
| Plano completo (abre a partir da Nutrição) | `App-Plano.dc.html` | INU-16 |
| Guia de compras (abre a partir da Nutrição; com aviso de "sem rede") | `App-Compras.dc.html` | INU-20, INU-25 |
| Código de barras | `App-Scanner.dc.html` | INU-21 |
| Progresso | `App-Progresso.dc.html` | INU-18 |
| Registar medição (abre a partir do Progresso) | `App-Registar.dc.html` | INU-18 |
| Hábitos: o que estás a manter e ferramentas | `App-Habitos.dc.html` | INU-17, INU-75 |
| O que estás a manter | `App-Semana.dc.html` | INU-17 |

### Fase seguinte (fora da primeira versão)
| Ecrã | Ficheiro |
|---|---|
| Diário alimentar (no separador Hábitos; o conteúdo ainda é o de 24/11 e não segue a INU-70) | `App-Diario.dc.html` |

## Revisão de 24 de novembro de 2026

Os ecrãs foram revistos contra as tarefas INU-5 a INU-28 e as decisões desse dia:

**App**
- O separador Diário saiu da barra. A barra fica com Início, Plano, Compras, Evolução e Documentos.
- O feedback semanal passou a ter as perguntas decididas, pela ordem decidida. O peso e o perímetro estão no fim, são opcionais e vêm pré-preenchidos.
- "O que estás a manter" e o início mostram os comportamentos dessas perguntas. A resposta curta da nutricionista aparece num cartão salmão claro.
- A evolução e o registo de medições têm massa gorda e massa muscular, em kg ou %.
- O guia de compras agrupa os alimentos do plano pela secção do alimento. Também mostra o aviso de "sem rede".
- O login explica o primeiro acesso pelo email do convite e o desbloqueio com Face ID ou impressão digital.
- O ecrã de consentimento é novo.

**Website**
- O login pede o código de uma app autenticadora como segundo passo, e a sessão dura 7 dias. No primeiro acesso registam-se duas apps autenticadoras (INU-37).
- O gestor da equipa passou para a fase seguinte. A página de utilizadores fica com as contas da app e explica o que faz desativar o acesso.
- Os pacientes têm a próxima consulta. O aviso "plano a terminar" lembra de marcar a consulta.
- **Mudou depois do mockup (INU-48, 02/12/2026):** criar paciente pede nome, grupo e data da consulta (hoje, editável); o email é opcional e a próxima consulta sai deste formulário (define-se na página da paciente). O convite é um botão à parte, "Convidar para a app", e o estado na app começa em "Sem app". A folha do plano tem "Imprimir / Guardar PDF". Os ecrãs do mockup ainda mostram criar = convidar.
- **Mudou depois do mockup (INU-61, 02/12/2026):** os documentos de apoio passam a estar numa **biblioteca da nutricionista** (cada documento carregado uma só vez, com um nome). Na página da paciente, a nutricionista marca os documentos da biblioteca que lhe dá; um documento carregado ali entra na biblioteca já marcado para essa paciente. Trocar o ficheiro na biblioteca atualiza-o para todas as pacientes que o têm ("Atualizado" na app); retirá-lo da biblioteca avisa quantas pacientes o têm. Os documentos de apoio da app (hoje na Nutrição, `App-Nutricao.dc.html`) mostram só os documentos marcados para a paciente. O mockup ainda não tem o ecrã da biblioteca e mostra documentos carregados em cada paciente.
- O resumo da paciente tem as perguntas do feedback, a massa gorda e a massa muscular (com a escolha kg ou %), e a próxima consulta.
- A folha do plano tem o dia do feedback semanal, as versões publicadas e o aviso sobre o fim do plano.
- A base de alimentos já não tem sugestões por IA. Tem uma secção por alimento e a lista de códigos de barras ligados.
- Os reports já não têm o diário alimentar. Têm a resposta curta ao feedback e os produtos por ligar.

## Revisão de 4 de dezembro de 2026 (INU-71)

Os separadores da app mudaram com a decisão da INU-70 (ver [docs/decisoes.md](../decisoes.md)):

- **A barra tem quatro separadores:** Início · Nutrição · Progresso · Hábitos. Todos os ecrãs da app a mostram.
- **Nutrição** (ecrã novo, `App-Nutricao`) reúne o que a nutricionista dá, só para ler. De cima para baixo: o plano (com "Ver o plano completo"), as receitas, o acesso ao guia de compras e os documentos de apoio. O antigo ecrã Documentos saiu. O Plano e o Guia de compras abrem a partir daqui, com "‹ Nutrição".
- **Progresso** é o antigo Evolução (`App-Evolucao` passou a `App-Progresso`), sem outras mudanças. O Registar medição abre a partir dele, com "‹ Progresso".
- **Hábitos** (ecrã novo, `App-Habitos`) reúne o que a paciente faz: "O que estás a manter" e as ferramentas escolhidas pela nutricionista. Mostra também a atividade física e o diário alimentar como "Depois da primeira versão".
- **Início:** só muda a barra. "Perguntar à Inês" aparece como nota "Depois da primeira versão".
- Na app diz-se "Ferramentas", nunca "coaching". Os títulos das receitas não prometem resultados, e as ferramentas usam convites ("Esta semana, repara em…").
- **Por atualizar:** o conteúdo do diário (`App-Diario`) ainda mostra as calorias à paciente. A INU-70 decidiu que só a nutricionista as vê. Fica para a tarefa do diário, que ainda não existe.
