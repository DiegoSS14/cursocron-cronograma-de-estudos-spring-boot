# Feature Specification: MVP de Planejamento e Acompanhamento de Estudos Pareto 80/20 (CursoCron)

**Feature Branch**: `001-pareto-study-mvp`

**Created**: 2026-12-15

**Status**: Draft

**Input**: User description: "Especificar o MVP da aplicação web/mobile responsiva de planejamento e acompanhamento de estudos para concursos baseada na metodologia Pareto 80/20, sem decisões de stack tecnológica ainda (foco em comportamento, domínio, fluxos e critérios de aceite). Inclui gestão manual de planos/tópicos com separação Principal vs. Baixo Risco e contrato desacoplado da origem (`MANUAL` / futuro `AI_GENERATED`), suporte a múltiplos cronogramas cíclicos associados ao calendário com sessões definidas como eventos contendo data e hora de início e fim, tela do dia com 4 KPIs determinísticos, check-in diário registrando data, hora e período de estudo, e tratamento de dia não concluído com 3 estratégias (Empurrar fila +1 dia, Reabsorver no ciclo / Fila Circular, Manter como está), preservando histórico imutável e experiência mobile-first."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Gestão Manual do Plano e Tópicos com Separação Pareto 80/20 (Priority: P1)

Como candidato a concurso público, quero criar e gerenciar manualmente meus planos de estudo e seus respectivos tópicos, separando claramente o **Bloco Principal (Pareto 80/20)** do **Bloco Secundário (Baixo Risco / Consulta Pontual)**, para concentrar minha energia nos assuntos de maior impacto na prova sem misturá-los com tópicos acessórios.

**Why this priority**: É a fundação estrutural do MVP. Sem o cadastro manual aderente ao contrato canônico e sem a separação visual e semântica Pareto 80/20 (Princípios I e II da Constituição), nenhum fluxo de cronograma, execução diária ou métrica pode existir.

**Independent Test**: Pode ser testada isoladamente criando um plano manual, cadastrando tópicos nos blocos `PRINCIPAL` e `BAIXO_RISCO`, editando, reordenando e excluindo/arquivando itens, verificando a separação visual permanente entre blocos e a consistência dos campos obrigatórios.

**Acceptance Scenarios**:

1. **Given** que o usuário está na gestão de planos sem nenhum plano cadastrado, **When** cria um novo plano informando título e concurso/banca alvo (texto livre), **Then** o sistema cria o plano com status `ATIVO`, data de criação registrada automaticamente e origem `MANUAL`, tornando-o disponível para cadastro de tópicos.
2. **Given** um plano ativo, **When** o usuário cadastra tópicos definindo Bloco (`PRINCIPAL` ou `BAIXO_RISCO`), Matéria, Assunto/Tópico Exato, Prioridade (`ALTA`, `MEDIA` ou `BAIXA`), Ação Recomendada para o Perfil e Meta de Questões (inteiro `>= 0`), **Then** o tópico inicia com status `NAO_INICIADO`, `0` questões realizadas e `0` acertos, sendo exibido exclusivamente na seção correspondente ao seu bloco.
3. **Given** um plano contendo tópicos nos dois blocos, **When** o usuário visualiza o plano (em celular ou desktop), **Then** o Bloco `PRINCIPAL` aparece no topo/centro com destaque visual primário e ordenado por impacto/prioridade (e ordem definida pelo usuário), enquanto o Bloco `BAIXO_RISCO` ("Baixo Risco / Consulta Pontual") aparece abaixo em seção visualmente distinta e discreta, sem somar suas metas ao total padrão do Bloco Principal.
4. **Given** um plano com múltiplos tópicos, **When** o usuário edita os dados de um tópico, altera sua ordem dentro do bloco, move um tópico entre `PRINCIPAL` e `BAIXO_RISCO`, arquiva o plano ou exclui um tópico sem execuções históricas, **Then** a alteração é persistida imediatamente e refletida na listagem respeitando o particionamento Pareto.
5. **Given** um tópico que já possui registros de execução no histórico, **When** o usuário tenta excluí-lo, **Then** o sistema bloqueia a exclusão destrutiva e oferece o arquivamento/inativação do tópico, mantendo todos os registros históricos já executados preservados e consultáveis.

---

### User Story 2 - Gestão de Múltiplos Cronogramas Cíclicos e Eventos com Período no Calendário (Priority: P1)

Como candidato, quero criar e gerenciar mais de um cronograma cíclico (ex.: turnos distintos, fases de preparação ou concursos diferentes), definindo a ordem de rotação dos tópicos, os dias disponíveis e o período de cada sessão como um evento com data e hora de início e fim, para projetar automaticamente minha agenda de estudos sem replanejar dia a dia manualmente.

**Why this priority**: Conecta o plano estático à rotina real de execução em sessões com horário definido (Princípio III). Permitir múltiplos cronogramas e períodos de início/fim reflete a rotina real de quem estuda em mais de um turno ou gerencia frentes paralelas.

**Independent Test**: Pode ser testada isoladamente pegando um ou mais planos com tópicos cadastrados, criando dois cronogramas cíclicos distintos com dias disponíveis e faixas de horário (`início` e `fim`), ajustando o período de um evento específico no calendário e verificando que as sessões futuras são projetadas na ordem exata de rotação exclusivamente nos dias e horários configurados.

**Acceptance Scenarios**:

1. **Given** um plano ativo com tópicos cadastrados, **When** o usuário cria um novo cronograma cíclico informando nome do cronograma, plano vinculado, sequência de slots do ciclo, data de início, dias disponíveis de estudo, quantidade de slots por dia e o período previsto de cada slot como evento (`hora de início` e `hora de fim`, com `fim > início`), **Then** o sistema projeta as sessões futuras no calendário como eventos com data/hora de início e fim e estado `PENDENTE`, respeitando a rotação contínua da fila apenas nas datas disponíveis.
2. **Given** que o usuário já possui um cronograma ativo, **When** cria um segundo cronograma (vinculado ao mesmo plano — por exemplo, turno da manhã e turno da noite — ou a outro plano ativo), **Then** ambos os cronogramas coexistem de forma independente, podendo ser ativados, pausados, arquivados ou filtrados separadamente no calendário.
3. **Given** uma sessão futura projetada como evento no calendário, **When** o usuário ajusta o período daquele evento específico (alterando data e hora de início e fim), **Then** o sistema valida que `fim > início`, atualiza o período previsto do evento e destaca visualmente eventual sobreposição de horário com outro evento existente sem sobrescrever nem perder sessões.
4. **Given** um cronograma cíclico já projetado com sessões passadas registradas e sessões futuras pendentes, **When** o usuário reordena os slots do ciclo, altera os dias disponíveis ou modifica os horários padrão daquele cronograma, **Then** o sistema recalcula exclusivamente as sessões futuras `PENDENTE` daquele cronograma específico, mantendo 100% inalteradas todas as sessões passadas já registradas e os demais cronogramas do usuário.
5. **Given** um usuário visualizando o calendário no celular ou desktop, **When** consulta seus cronogramas, **Then** identifica claramente para cada evento projetado o horário de início e fim, o cronograma de origem, o tópico previsto, a matéria, a prioridade e o bloco.

---

### User Story 3 - Tela do Dia com Execução Guiada e KPIs Determinísticos (Priority: P1)

Como candidato, quero abrir o aplicativo no celular ou desktop e ver imediatamente meus 4 KPIs globais no topo e o(s) tópico(s) previsto(s) para hoje com a Ação Recomendada e histórico recente, para começar a estudar em segundos com clareza total do meu progresso real.

**Why this priority**: É o núcleo operacional diário do MVP (Princípios IV e V). Entrega valor imediato na abertura do app e mantém o foco do estudante no Pareto 80/20.

**Independent Test**: Pode ser testada isoladamente abrindo a Tela do Dia para um plano ativo com sessões projetadas e execuções prévias, validando o cálculo exato dos 4 KPIs (recorte Bloco Principal por padrão e alternância explícita para Consolidado) e a exibição completa da sessão de hoje.

**Acceptance Scenarios**:

1. **Given** um plano ativo com tópicos e sessões registradas, **When** o usuário acessa a Tela do Dia, **Then** o cabeçalho exibe os 4 KPIs globais calculados deterministicamente apenas sobre os tópicos do Bloco `PRINCIPAL` por padrão, com identificação visual explícita do recorte ativo: `Meta Total de Questões`, `Questões Realizadas`, `Progresso Geral (%)` e `Média de Acertos (%)`.
2. **Given** que os KPIs estão sendo exibidos no recorte padrão (`PRINCIPAL`), **When** o usuário ativa a visualização `Consolidado`, **Then** os 4 KPIs são recalculados imediatamente incluindo os tópicos de `PRINCIPAL` e `BAIXO_RISCO`, mantendo um indicador visual claro de que o modo consolidado está ativo, e retornando ao isolamento do Bloco Principal ao desativar.
3. **Given** que existem uma ou mais sessões programadas para a data atual (de um ou múltiplos cronogramas ativos), **When** o usuário abre a Tela do Dia, **Then** visualiza os eventos previstos para hoje ordenados cronologicamente por horário de início — com opção de filtrar por cronograma específico — exibindo para cada evento: período previsto (`início` e `fim`), nome do cronograma, Matéria, Assunto/Tópico Exato, Bloco, Prioridade, Ação Recomendada para o Perfil, Meta de Questões vs. Acumulado atual do tópico, `% de Acertos` do tópico e resumo das execuções recentes (com data e hora).
4. **Given** que o plano não possui registros de execução ainda (`Questões Realizadas = 0`) ou possui `Meta Total de Questões = 0`, **When** a Tela do Dia é exibida, **Then** os KPIs exibem valores determinísticos e seguros (`0` e `0%` ou indicador neutro equivalente), nunca apresentando erros, `NaN`, valores infinitos ou porcentagens inválidas.
5. **Given** que não há sessão agendada para hoje (ex.: dia de folga configurado), **When** o usuário abre a Tela do Dia, **Then** o sistema informa claramente que hoje é um dia livre, mostra a data e o tópico da próxima sessão prevista e oferece atalho para consulta pontual ou antecipação opcional.

---

### User Story 4 - Check-in Diário de Sessão Concluída (Priority: P1)

Como candidato, quero registrar rapidamente o check-in da sessão do dia informando quantas questões fiz e quantas acertei (inclusive `0` questões quando estudar apenas teoria/revisão) e atualizar o status do tópico, para manter meu progresso e minha taxa de acertos sempre atualizados em tempo real.

**Why this priority**: Fecha o ciclo operacional diário (Princípio IV). Sem o check-in simples e rápido, não há alimentação de histórico imutável nem atualização real dos KPIs.

**Independent Test**: Pode ser testada isoladamente executando o check-in de uma sessão pendente com diferentes combinações (com questões e acertos, com 0 questões, com acertos inválidos) e conferindo a gravação no histórico imutável e a atualização instantânea dos contadores do tópico e dos 4 KPIs globais.

**Acceptance Scenarios**:

1. **Given** uma sessão `PENDENTE` na Tela do Dia, **When** o usuário aciona "Concluir sessão", confirma ou ajusta o período real estudado (`data e hora de início` e `data e hora de fim`, pré-preenchidos com o período do evento para rapidez), informa `30` questões feitas e `24` acertos, e confirma mantendo o status do tópico como `EM_ANDAMENTO`, **Then** a sessão passa para `CONCLUIDO`, é gravado um registro imutável no histórico com data e hora do registro, período estudado (`início` e `fim`), questões (`30`) e acertos (`24`), os acumulados do tópico aumentam em `+30` e `+24`, o `% de Acertos` do tópico e os 4 KPIs do topo são recalculados imediatamente e o status do tópico passa de `NAO_INICIADO` para `EM_ANDAMENTO`.
2. **Given** uma sessão `PENDENTE` dedicada apenas a teoria ou revisão, **When** o usuário conclui a sessão informando `0` questões feitas e `0` acertos (com data/hora de início e fim válidas), **Then** o sistema aceita o registro normalmente, marca a sessão como `CONCLUIDO` no histórico imutável com seu período e horário registrados e preserva intacta a média de acertos anterior do tópico sem erro de divisão por zero.
3. **Given** o formulário de check-in aberto, **When** o usuário conclui a sessão e marca o tópico como `DOMINADO`, **Then** o sistema atualiza o status do tópico para `DOMINADO` simultaneamente ao registro da sessão.
4. **Given** o formulário de check-in aberto, **When** o usuário tenta informar número negativo, acertos maiores que a quantidade de questões feitas (ex.: `10` questões e `12` acertos) ou um período inválido onde a data/hora de fim é igual ou anterior à data/hora de início, **Then** o sistema bloqueia o salvamento e exibe mensagem clara de validação específica para o campo inválido.
5. **Given** qualquer tela do sistema, **When** o usuário inspeciona os valores acumulados de um tópico ou os 4 KPIs globais, **Then** não existe campo para digitar ou sobrescrever manualmente os totais agregados; todos os números correspondem exatamente à soma determinística dos registros de execução gravados.

---

### User Story 5 - Tratamento de Dia Não Concluído com 3 Estratégias Determinísticas (Priority: P2)

Como candidato que enfrenta imprevistos na rotina, quero poder marcar um dia/sessão programado como não concluído e escolher explicitamente entre 3 estratégias claras de reagendamento — **Empurrar fila (+1 dia)**, **Reabsorver no ciclo (Fila Circular)** ou **Manter como está** — para adaptar minha agenda sem perder a motivação e sem corromper o histórico dos dias anteriores.

**Why this priority**: É o principal diferencial de resiliência do CursoCron (Princípio III). Garante adesão de longo prazo ao plano de estudos, mas depende dos fluxos P1 (plano, ciclo e execução) para operar.

**Independent Test**: Pode ser testada isoladamente criando um calendário determinístico com sessões passadas concluídas e futuras pendentes, aplicando cada uma das 3 estratégias sobre uma sessão não concluída e verificando que a nova projeção é 100% reproduzível e que nenhum registro passado foi modificado.

**Acceptance Scenarios**:

1. **Given** uma sessão `PENDENTE` (de hoje ou de data anterior ainda em aberto) e sessões passadas já registradas no histórico, **When** o usuário seleciona "Não concluído", **Then** o sistema apresenta obrigatoriamente as 3 opções explícitas — `Empurrar fila (+1 dia)`, `Reabsorver no ciclo (Fila Circular)` e `Manter como está` — explicando resumidamente o efeito de cada uma antes da confirmação.
2. **Given** que o usuário escolhe **`Empurrar fila (+1 dia)`** em uma sessão de determinado cronograma, **When** confirma a ação, **Then** o sistema registra a ocorrência no histórico com data e hora sem apagar registros anteriores, move o(s) tópico(s) pendente(s) para o próximo dia/horário disponível daquele cronograma e desloca em cascata toda a fila futura `PENDENTE` exclusivamente daquele cronograma, preservando intactos os dias passados e os demais cronogramas do usuário.
3. **Given** que o usuário escolhe **`Reabsorver no ciclo (Fila Circular)`** para um tópico não concluído, **When** confirma a ação, **Then** o sistema registra o tópico da data/período original como `NAO_CONCLUIDO` no histórico imutável (com data e hora) e reinsere esse tópico no próximo slot livre do cronograma ou ao final da volta atual do ciclo (preservando a ordem relativa caso múltiplos tópicos sejam reabsorvidos), mantendo intactas todas as datas e horários já atribuídos às sessões futuras da volta corrente sem efeito dominó.
4. **Given** que o usuário escolhe **`Manter como está`**, **When** confirma a ação, **Then** o sistema registra a sessão da data original como `NAO_CONCLUIDO` no histórico imutável (com data e hora) e mantém completamente inalteradas todas as datas, horários e tópicos das sessões futuras já agendadas.
5. **Given** um mesmo estado inicial de calendário, ciclo e pendência, **When** a mesma estratégia é executada repetidamente em ambientes ou testes distintos, **Then** o resultado produzido no cronograma futuro e no histórico é 100% idêntico e determinístico.

---

### User Story 6 - Consulta Pontual de Tópicos de Baixo Risco e Histórico de Estudo (Priority: P3)

Como candidato, quero poder registrar estudos avulsos (consulta pontual) em tópicos do Bloco `BAIXO_RISCO` e consultar o histórico de sessões de qualquer tópico ou data, para cobrir assuntos periféricos estrategicamente sem poluir meu cronograma principal nem perder a rastreabilidade das questões resolvidas.

**Why this priority**: Completa o uso prático do Bloco `BAIXO_RISCO` ("Consulta Pontual / Rede de Segurança") e dá transparência ao histórico imutável, sem bloquear o valor central dos fluxos P1 e P2.

**Independent Test**: Pode ser testada isoladamente registrando uma sessão pontual de questões em um tópico `BAIXO_RISCO`, confirmando que os KPIs padrão (Bloco Principal) não são alterados, que os KPIs no modo `Consolidado` refletem o novo registro e que o histórico exibe o registro imutável.

**Acceptance Scenarios**:

1. **Given** um tópico pertencente ao Bloco `BAIXO_RISCO`, **When** o usuário registra uma sessão avulsa de consulta pontual informando período (`data e hora de início` e `fim`), questões feitas e acertos, **Then** o registro é gravado no histórico imutável com data e hora, os acumulados do próprio tópico são atualizados, os KPIs padrão (Bloco Principal) permanecem inalterados e os KPIs no modo `Consolidado` passam a refletir o estudo realizado.
2. **Given** um plano com múltiplas sessões passadas (`CONCLUIDO` e `NAO_CONCLUIDO`), **When** o usuário consulta o histórico do plano ou de um tópico específico, **Then** visualiza cronologicamente todas as execuções com data, horário/período (`início` e `fim`), cronograma de origem (quando aplicável), tópico, estado final, questões feitas, acertos e estratégia aplicada (quando não concluído), mesmo após sucessivos reagendamentos futuros.

---

### Edge Cases

- **Sessão concluída com `0` questões**: Permitida (estudo teórico/revisão). Registra `CONCLUIDO` no histórico, soma `0` em realizadas/acertos e não altera a taxa de acertos acumulada (se total acumulado for `0`, exibe `0%` ou `—` sem erro de divisão por zero).
- **Plano ou Bloco Principal com `Meta Total de Questões = 0`**: `Progresso Geral (%)` retorna `0%` de forma determinística, sem `NaN` ou infinito.
- **Tópico que ultrapassa a própria Meta de Questões**: No cálculo de `Progresso Geral (%)`, cada tópico contribui no máximo até a sua própria `Meta de Questões` (`min(feitas_i, meta_i)`), evitando que o excesso de questões em um tópico mascare o déficit de outros tópicos do plano. Entretanto, `Questões Realizadas` e `Média de Acertos (%)` continuam contabilizando 100% das questões e acertos reais registrados.
- **Acertos ou período inválidos no agendamento/check-in**: Valores `< 0`, decimais, `acertos > questões feitas` ou período de evento com `data/hora de fim <= data/hora de início` são recusados com feedback imediato.
- **Sobreposição de horários entre eventos (no mesmo cronograma ou entre múltiplos cronogramas ativos)**: Quando dois eventos coincidem parcial ou totalmente no mesmo intervalo de data e hora, o sistema exibe um indicador visual claro de conflito de horário sem excluir nem sobrescrever nenhum dos eventos, permitindo ao usuário ajustar os horários livremente.
- **Evento atravessando a virada da meia-noite**: Caso o usuário defina um período que comece em um dia e termine na madrugada do dia seguinte (ex.: `23:00` às `00:30`), o sistema aceita normalmente desde que `data/hora de fim > data/hora de início`, exibindo o período completo de forma inequívoca.
- **Pausa, arquivamento ou exclusão de um cronograma com histórico**: Ao pausar ou arquivar um cronograma, suas sessões futuras `PENDENTE` deixam de ser exibidas como ativas na Tela do Dia, mas todos os registros históricos já gravados permanecem preservados e contabilizados nos acumulados dos tópicos e KPIs do plano; cronogramas com histórico não podem ter seus registros passados apagados por exclusão.
- **Múltiplas sessões passadas sem check-in (ausência por vários dias)**: Sessões anteriores que ficaram `PENDENTE` não são apagadas nem reagendadas automaticamente; permanecem listadas como pendências em atraso em ordem cronológica para que o usuário realize check-in retroativo ou escolha explicitamente uma das 3 estratégias.
- **"Empurrar fila (+1 dia)" atravessando dias de folga**: Ao empurrar uma sessão de sexta-feira quando sábado e domingo são indisponíveis, o sistema move a sessão para o próximo **dia disponível** (segunda-feira) e desloca em cascata todas as sessões futuras pelos dias disponíveis seguintes, nunca agendando em dia bloqueado/folga.
- **Plano sem nenhum dia disponível no calendário ou ciclo sem tópicos**: O sistema impede gerar projeção vazia silenciosamente e orienta o usuário a selecionar ao menos 1 dia disponível e 1 tópico no ciclo.
- **Exclusão de tópico ou arquivamento de plano com histórico**: Operações administrativas nunca podem destruir ou alterar registros de histórico passado; exclusão de tópico com histórico é convertida em arquivamento/inativação ou mantém referência histórica imutável.
- **Múltiplos tópicos programados na mesma data**: O check-in (`CONCLUIDO` ou `NAO_CONCLUIDO`) e a escolha da estratégia de reagendamento operam individualmente por tópico/evento daquele dia, permitindo concluir um tópico e aplicar uma das 3 estratégias apenas ao tópico pendente; se múltiplos tópicos do mesmo dia forem reabsorvidos na Fila Circular, entram no próximo slot livre ou ao final da volta atual preservando sua ordem relativa original.
- **Troca de plano em foco e filtros de múltiplos cronogramas**: Ao alternar o plano selecionado em foco ou filtrar por um cronograma específico, os 4 KPIs refletem sempre de forma explícita o Plano de Estudos selecionado em foco, enquanto a agenda e a Tela do Dia exibem os eventos do(s) cronograma(s) conforme o filtro escolhido, mantendo intactos os dados e históricos de planos e cronogramas arquivados/pausados.

## Requirements *(mandatory)*

### Functional Requirements

#### Gestão de Planos, Tópicos e Contrato Canônico (Desacoplado da Origem)

- **FR-001**: O sistema DEVE permitir criar, visualizar, editar, arquivar/reativar e excluir Planos de Estudos contendo obrigatoriamente: identificador estável, título, concurso/banca alvo (texto livre), status (`ATIVO` ou `ARQUIVADO`), data e hora de criação e origem (`MANUAL` no MVP).
- **FR-002**: O contrato de domínio de Plano e Tópicos DEVE ser agnóstico à origem, aceitando explicitamente o metadado de origem (`MANUAL` no MVP e preparado contratualmente para `AI_GENERATED` no futuro), de modo que o motor de cronograma cíclico, a Tela do Dia, o registro de execuções e o cálculo de KPIs operem exclusivamente sobre o contrato estruturado sem depender de estados ou fluxos do cadastro manual.
- **FR-003**: O sistema DEVE permitir criar, visualizar, editar, reordenar e inativar/excluir Tópicos de Estudo vinculados a um Plano, exigindo obrigatoriamente: identificador estável, `Bloco` (`PRINCIPAL` ou `BAIXO_RISCO`), `Matéria`, `Assunto / Tópico Exato`, `Prioridade` (`ALTA`, `MEDIA` ou `BAIXA`), `Ação Recomendada para o Perfil`, `Meta de Questões` (inteiro `>= 0`) e `Status` (`NAO_INICIADO`, `EM_ANDAMENTO` ou `DOMINADO`, iniciando em `NAO_INICIADO`).
- **FR-004**: O sistema DEVE particionar visual e semanticamente os tópicos do plano em exatamente dois grupos mutuamente exclusivos:
  - **Bloco Principal (Pareto 80/20)**: exibido no topo/centro com destaque visual primário, ordenado por impacto/prioridade e ordem definida pelo usuário.
  - **Bloco Secundário (`BAIXO_RISCO` — "Baixo Risco / Consulta Pontual")**: exibido abaixo do Bloco Principal com hierarquia visual discreta e isolado das metas principais por padrão.
- **FR-005**: O sistema NÃO DEVE permitir que a exclusão ou edição estrutural de um tópico ou plano apague, sobrescreva ou corrompa registros de execuções históricas já concluídas ou marcadas como não concluídas; para tópicos que já possuam histórico de execução, a exclusão destrutiva DEVE ser bloqueada e substituída por inativação/arquivamento do tópico.

#### Múltiplos Cronogramas Cíclicos, Eventos com Período e Calendário

- **FR-006**: O sistema DEVE permitir criar, nomear, visualizar, editar, pausar/reativar, arquivar e excluir múltiplos Cronogramas Cíclicos por usuário — podendo vincular mais de um cronograma ao mesmo Plano de Estudos ou a planos distintos — definindo para cada cronograma: título/nome, plano vinculado, status (`ATIVO`, `PAUSADO` ou `ARQUIVADO`), ordem sequencial de rotação dos tópicos em slots do ciclo, data de início, dias disponíveis no calendário (dias da semana recorrentes e exceções de folga/indisponibilidade), quantidade de slots por dia disponível e período padrão de evento (`hora de início` e `hora de fim`) para os slots agendados.
- **FR-007**: O sistema DEVE projetar automaticamente as sessões futuras de cada cronograma ativo no calendário como eventos com `data e hora de início prevista` e `data e hora de fim prevista`, seguindo rigorosamente a ordem rotativa do ciclo apenas sobre os dias disponíveis configurados, iniciando cada evento com estado `PENDENTE`, e permitindo editar o período (`início` e `fim`) de uma sessão específica com validação obrigatória de `fim > início` e alerta visual em caso de sobreposição de horários entre eventos.
- **FR-008**: Na projeção automática de qualquer Cronograma Cíclico, o sistema DEVE aplicar de forma determinística as seguintes regras de participação:
  - Tópicos marcados como `DOMINADO` saem automaticamente das projeções futuras pendentes do ciclo (preservando 100% do histórico passado já executado e podendo retornar automaticamente às futuras projeções caso o usuário altere o status novamente para `EM_ANDAMENTO` ou `NAO_INICIADO`).
  - Tópicos do Bloco `BAIXO_RISCO` ficam fora do ciclo automático por padrão (reservados para estudo em consulta pontual), podendo ser adicionados ao ciclo apenas mediante inclusão manual explícita pelo usuário.
- **FR-009**: Qualquer alteração na ordem do ciclo, nos dias disponíveis, nos horários padrão ou no status de um cronograma DEVE afetar exclusivamente as sessões futuras com estado `PENDENTE` daquele cronograma específico, preservando integralmente todo o histórico de sessões passadas (`CONCLUIDO` ou `NAO_CONCLUIDO`) e os demais cronogramas existentes.

#### Tela do Dia e KPIs Determinísticos

- **FR-010**: A Tela do Dia DEVE exibir no topo exatamente 4 KPIs globais do plano ativo, derivados deterministicamente a partir do contrato do plano e dos registros reais de execução:
  1. `Meta Total de Questões`: soma das `Meta de Questões` dos tópicos do escopo ativo.
  2. `Questões Realizadas`: soma das questões registradas nas execuções dos tópicos do escopo ativo.
  3. `Progresso Geral (%)`: percentual derivado entre questões realizadas e meta total do escopo ativo.
  4. `Média de Acertos (%)`: razão `(Total de Acertos / Total de Questões Realizadas) × 100` do escopo ativo.
- **FR-011**: O cálculo de `Progresso Geral (%)` DEVE aplicar teto individual por tópico conforme a fórmula determinística `soma(min(Questões Realizadas_i, Meta_i)) / soma(Meta_i) × 100` sobre os tópicos do escopo ativo (`PRINCIPAL` por padrão ou `Consolidado`), garantindo que exceder a meta em um tópico não mascare déficit em outros tópicos, enquanto `Questões Realizadas` e `Média de Acertos (%)` continuam refletindo 100% dos registros reais executados.
- **FR-012**: Por padrão, os 4 KPIs globais DEVEM considerar exclusivamente os tópicos do Bloco `PRINCIPAL` (Pareto 80/20), oferecendo ao usuário um controle explícito e claramente rotulado para alternar para a visão `Consolidado` (`PRINCIPAL` + `BAIXO_RISCO`).
- **FR-013**: Todos os cálculos de KPIs e contadores acumulados por tópico (`Questões Realizadas`, `Acertos` e `% de Acertos`) DEVEM tratar de forma segura e determinística os casos de borda (`Questões Realizadas = 0`, `Meta Total = 0`, ausência de execuções), proibindo divisão por zero, `NaN` ou edição manual direta e desconexa de valores agregados.
- **FR-014**: A Tela do Dia DEVE apresentar os eventos/tópicos previstos para a data atual (de todos os cronogramas ativos ou filtrados por um cronograma específico), ordenados cronologicamente por horário de início, exibindo: período previsto (`início` e `fim`), nome do cronograma, Matéria, Assunto/Tópico Exato, Bloco, Prioridade, Ação Recomendada para o Perfil, Meta de Questões, contadores acumulados atuais (`Questões Realizadas`, `Acertos` e `% de Acertos`), status atual e resumo das execuções recentes daquele tópico (data, horário/período, desfecho e questões/acertos).

#### Check-in Diário e Histórico Imutável

- **FR-015**: Ao realizar o check-in de conclusão (`CONCLUIDO`) de uma sessão programada (ou registrar consulta pontual em tópico `BAIXO_RISCO`), o sistema DEVE registrar **data e hora** da execução e permitir definir/confirmar o período efetivo do evento (`data e hora de início` e `data e hora de fim`, validando `fim > início` e oferecendo pré-preenchimento com o período planejado da sessão), exigir `Questões Feitas` (inteiro `>= 0`) e `Acertos` (inteiro `>= 0` e `<= Questões Feitas`), aceitando `0` questões para sessões de teoria/revisão, e permitir atualizar o status do tópico (`EM_ANDAMENTO` ou `DOMINADO`).
- **FR-016**: Ao confirmar o check-in (ou registrar uma sessão como `NAO_CONCLUIDO`), o sistema DEVE gravar imediatamente um registro de execução no histórico imutável contendo data e hora do registro e período associado (`início` e `fim`), recalculando em tempo real os acumulados do tópico, o `% de Acertos` e os 4 KPIs do topo.

#### Tratamento de Dia Não Concluído (3 Estratégias)

- **FR-017**: O check-in e o tratamento de não conclusão DEVEM operar em granularidade individual por tópico/evento programado (permitindo concluir parcialmente um dia com múltiplos tópicos). Quando um tópico/evento programado não é concluído, o sistema DEVE exigir a seleção explícita de exatamente uma das 3 estratégias determinísticas aplicadas exclusivamente ao cronograma daquela sessão, preservando integralmente o histórico passado e os demais cronogramas:
  1. **`Empurrar fila (+1 dia)`**: desloca o tópico/evento pendente para o próximo dia/horário disponível daquele cronograma no calendário e desloca em cascata todas as sessões futuras `PENDENTE` do mesmo cronograma pelos dias disponíveis subsequentes.
  2. **`Reabsorver no ciclo (Fila Circular)`**: registra o tópico/evento na data e período originais como `NAO_CONCLUIDO` no histórico imutável (com data e hora) e reinsere o tópico no próximo slot livre do cronograma ou ao final da volta atual do ciclo (preservando a ordem relativa caso múltiplos tópicos do mesmo dia sejam reabsorvidos), mantendo intactas todas as datas e horários já atribuídos às sessões futuras da volta corrente sem efeito dominó.
  3. **`Manter como está`**: registra o tópico/evento como `NAO_CONCLUIDO` no histórico imutável (com data e hora) e mantém intactas todas as sessões futuras já projetadas.
- **FR-018**: Para um mesmo estado de calendário, configuração de ciclo e estratégia escolhida, o resultado do reagendamento DEVE ser 100% determinístico e reproduzível.
- **FR-019**: Sessões de datas anteriores que permaneceram `PENDENTE` DEVEM ser apresentadas ao usuário em ordem cronológica para resolução explícita (check-in retroativo como `CONCLUIDO` ou tratamento via uma das 3 estratégias de `NAO_CONCLUIDO`), sem nunca reagendar ou descartar pendências silenciosamente.

#### Experiência Mobile-First e Limites Estritos de MVP

- **FR-020**: Todas as telas críticas do MVP — gestão de plano/tópicos com separação Pareto, configuração/visualização do cronograma cíclico, Tela do Dia com KPIs, check-in diário e escolha das 3 estratégias de não conclusão — DEVEM ser responsivas com abordagem **mobile-first**, mantendo leitura confortável e operação rápida tanto em smartphones quanto em desktops.
- **FR-021**: O MVP NÃO DEVE conter chat com IA, busca/raspagem automática de editais, geração automática de planos por IA, autenticação multiusuário complexa ou integrações externas.

### Key Entities *(include if feature involves data)*

- **Plano de Estudos**: Unidade raiz de planejamento do candidato. Atributos principais: identificador estável, título, concurso/banca alvo (texto livre), status (`ATIVO` | `ARQUIVADO`), data e hora de criação e origem (`MANUAL` no MVP; contrato preparado para `AI_GENERATED`). Possui relação de um para muitos com Tópicos de Estudo e de um para muitos com Cronogramas Cíclicos.
- **Tópico de Estudo**: Unidade de conteúdo vinculada a um Plano de Estudos. Atributos principais: identificador estável, referência ao plano, `Bloco` (`PRINCIPAL` | `BAIXO_RISCO`), `Matéria`, `Assunto / Tópico Exato`, `Prioridade` (`ALTA` | `MEDIA` | `BAIXA`), posição/ordem no bloco, `Ação Recomendada para o Perfil`, `Meta de Questões` (inteiro `>= 0`), `Status` (`NAO_INICIADO` | `EM_ANDAMENTO` | `DOMINADO`) e estado de ciclo de vida (ativo ou arquivado para proteção histórica). Contadores derivados exclusivamente do histórico (nunca editados manualmente): `Questões Realizadas`, `Acertos` e `% de Acertos`.
- **Cronograma Cíclico**: Agenda rotativa nomeada associada a um Plano de Estudos (o usuário pode manter múltiplos cronogramas simultâneos, no mesmo plano ou em planos distintos). Atributos principais: identificador estável, nome/título do cronograma, referência ao plano, status (`ATIVO` | `PAUSADO` | `ARQUIVADO`), data e hora de criação, sequência ordenada de slots (referenciando Tópicos de Estudo), data de início do ciclo, dias da semana disponíveis, datas específicas bloqueadas ou liberadas (exceções de calendário), quantidade de slots por dia de estudo e janelas de horário padrão (`hora de início` e `hora de fim`) para geração dos eventos.
- **Sessão Programada no Calendário (Evento de Estudo)**: Projeção de estudo agendada como um evento no calendário, pertencente a um Cronograma Cíclico específico. Atributos principais: identificador estável, referência ao plano, referência ao cronograma, `data e hora de início prevista`, `data e hora de fim prevista` (`fim > início`), tópico(s) previsto(s), posição de origem no ciclo e estado operacional (`PENDENTE` | `CONCLUIDO` | `NAO_CONCLUIDO`).
- **Registro de Histórico Imutável**: Evento permanente de execução ou encerramento de estudo (proveniente de sessão agendada ou consulta pontual). Atributos principais: identificador estável, referência ao plano, referência opcional ao cronograma (com nome preservado para legibilidade histórica), referência ao tópico (com dados de identificação preservados para legibilidade histórica), referência opcional à sessão agendada, período planejado (`início` e `fim`, quando originado de evento agendado), período efetivo estudado (`data e hora de início` e `data e hora de fim`), data e hora exata do registro, desfecho (`CONCLUIDO` | `NAO_CONCLUIDO`), `Questões Feitas` (inteiro `>= 0`), `Acertos` (inteiro `>= 0`), estratégia aplicada quando `NAO_CONCLUIDO` (`Empurrar fila (+1 dia)` | `Reabsorver no ciclo (Fila Circular)` | `Manter como está`) e status resultante do tópico. É estritamente somente inclusão (nunca sobrescrito ou removido por reagendamentos futuros).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Um novo usuário consegue criar um plano de estudos manual com 10 tópicos distribuídos entre Bloco Principal e Bloco Baixo Risco e gerar seu primeiro cronograma cíclico projetado no calendário em menos de 5 minutos.
- **SC-002**: Na Tela do Dia em dispositivo móvel (viewport estreito de smartphone), um usuário consegue visualizar o tópico do dia com sua Ação Recomendada e concluir o check-in diário (informando questões e acertos) em até 3 interações principais e em menos de 20 segundos.
- **SC-003**: 100% dos cenários de cálculo dos 4 KPIs globais e dos contadores por tópico (incluindo alternância `PRINCIPAL` vs. `Consolidado`, `0` questões realizadas e `Meta Total = 0`) produzem valores matematicamente exatos e determinísticos derivados exclusivamente dos registros reais, com zero ocorrências de `NaN`, divisão por zero ou divergência entre detalhe e topo.
- **SC-004**: 100% das operações de tratamento de dia não concluído nas 3 estratégias (`Empurrar fila +1 dia`, `Reabsorver no ciclo` e `Manter como está`) e de edição/reordenação de um cronograma preservam integralmente 100% dos registros de histórico passado (zero registros alterados ou apagados), mantêm intactos os demais cronogramas do usuário e produzem projeções 100% idênticas quando executadas sobre o mesmo estado inicial.
- **SC-005**: 100% das telas de planejamento e acompanhamento mantêm separação visual inequívoca entre Bloco Principal (80/20) e Bloco Baixo Risco, garantindo que em 100% das aberturas padrão da Tela do Dia os KPIs reflitam exclusivamente o Bloco Principal.
- **SC-006**: Um plano construído diretamente via contrato canônico com origem `AI_GENERATED` (em teste de contrato sem passagem pela interface de formulário manual) funciona integralmente no motor de cronograma cíclico, na Tela do Dia, no check-in e no cálculo de KPIs sem nenhuma adaptação ou erro.

## Assumptions

- **Uso individual no MVP (sem multiusuário complexo)**: O MVP atende um único estudante por instância/ambiente local ou pessoal, sem fluxos de gestão de equipes, permissões complexas, convites ou compartilhamento social.
- **Plano em foco nos KPIs vs. múltiplos cronogramas na agenda**: O usuário pode manter múltiplos planos e múltiplos cronogramas ativos simultaneamente; os 4 KPIs globais do topo exibem sempre os indicadores determinísticos do Plano de Estudos selecionado em foco (com troca rápida entre planos), enquanto a Tela do Dia e o calendário permitem ver todos os eventos dos cronogramas ativos em conjunto (ordenados por horário de início) ou filtrar por um cronograma específico.
- **Pré-preenchimento rápido de data e hora no check-in**: Para preservar a velocidade mobile-first (`SC-002`), o formulário de check-in já vem pré-preenchido com o período (`início` e `fim`) do evento agendado (ou com data/hora atual em consultas pontuais), permitindo confirmar em poucos toques ou editar o horário real quando desejado.
- **Precisão de arredondamento dos percentuais**: Percentuais exibidos na interface (`Progresso Geral (%)`, `Média de Acertos (%)` e `% de Acertos` por tópico) são apresentados com até 1 casa decimal a partir da razão exata entre os totais inteiros do escopo ativo.
- **Consulta pontual de `BAIXO_RISCO`**: Tópicos do Bloco `BAIXO_RISCO` podem receber registros de estudo avulsos com data e hora (período de início e fim) a qualquer momento na área do bloco, gerando registros no histórico imutável que atualizam seus próprios contadores e aparecem nos KPIs apenas quando o usuário ativa a visão `Consolidado`.
- **Datas, horários e fuso horário**: A "data/hora atual" e os períodos dos eventos respeitam o relógio e o fuso horário local do dispositivo do usuário (sem dependência de sincronização externa complexa).
- **Horizonte de projeção do calendário**: O cronograma cíclico projeta visualmente uma janela futura contínua (ex.: próximas semanas/mês corrente com navegação para meses seguintes), renovada dinamicamente conforme o ciclo gira e os dias avançam.

## Constitutional Compliance

Verificação explícita exigida pela [Constituição do CursoCron](file:///c:/Users/Diego/Documents/dev-projects/pessoal/cursocron/.specify/memory/constitution.md):

- **Princípio I (Separação Origem vs. Execução)**: Atendido por `FR-001`, `FR-002`, `Key Entities` (`origem: MANUAL | AI_GENERATED`) e `SC-006`. O motor de ciclo, check-in e KPIs consomem exclusivamente o contrato canônico.
- **Princípio II (Hierarquia Visual e de Domínio Pareto 80/20)**: Atendido por `FR-003`, `FR-004`, `FR-012`, `User Story 1`, `User Story 6` e `SC-005`, isolando `PRINCIPAL` de `BAIXO_RISCO` em telas e KPIs padrão.
- **Princípio III (Integridade do Cronograma Cíclico e Imutabilidade Histórica)**: Atendido por `FR-005` a `FR-009`, `FR-017` a `FR-019`, `User Story 2`, `User Story 5` e `SC-004`. As 3 estratégias são explícitas, determinísticas e preservam 100% do histórico passado.
- **Princípio IV (Consistência Determinística de Métricas e KPIs)**: Atendido por `FR-010` a `FR-013`, `FR-015`, `FR-016`, `User Story 3`, `User Story 4` e `SC-003`. Totais são sempre derivados dos registros reais, com proteção contra divisão por zero e proibição de edição manual desconexa.
- **Princípio V (Escopo Estrito de MVP e Mobile-First)**: Atendido por `FR-020`, `FR-021` e `SC-002`, excluindo expressamente IA, busca de editais e integrações externas e priorizando operação rápida em smartphone e desktop.
