# Feature Specification: Data Fim do Cronograma e Slots por Dia da Semana

**Feature Branch**: `002-schedule-end-date-day-slots`

**Created**: 2026-12-15

**Status**: Draft

**Input**: User description: "Encontrei um bug, na tela ScheduleManagerPanel no campo Horizonte quando eu defino era para limitar o período que eu defini ou data, porém isso não está acontecendo, atualmente o cronograma que eu defino está ocupando todos os períodos infinitamente. Quero investigar e corrigir esse problema. Além disso eu prefiro que ao invés de definir a quantidade de dias, defina uma data fim, será mais intuitivo para o usuário. Além disso a janela de horário ao invés de ser algo separado deveria ser integrada aos slots, definindo assim o horário e o conteúdo que será abordado naquele horário, além disso cada dia deveria ter a sua própria fila, pois cada dia pode ter uma particularidade de horário."

## Contexto do Problema

**Comportamento atual (bug)**: O campo "Horizonte (7–90 dias)" do formulário de cronograma cíclico é tratado pelo sistema como uma *janela de antecedência renovável*, e não como um limite. Sempre que o usuário navega no calendário para um período além das sessões já projetadas, o sistema gera automaticamente novas sessões para esse período. Na prática, o cronograma ocupa o calendário indefinidamente, independentemente do valor informado.

**Comportamento esperado**: O cronograma DEVE existir apenas dentro do período definido pelo usuário (da data de início até a data fim). Nenhuma sessão deve aparecer no calendário após a data fim.

**Problemas de usabilidade adicionais**:

- Informar "quantidade de dias" exige que o usuário faça contas mentais; uma data fim explícita é mais intuitiva.
- Os horários (janelas) e o conteúdo (fila de tópicos) são configurados em blocos separados, o que impede o usuário de dizer "das 19h às 20h30 eu estudo o tópico X".
- Todos os dias disponíveis compartilham os mesmos horários e a mesma fila, embora cada dia da semana possa ter uma rotina diferente (ex.: segunda à noite, sábado de manhã com mais slots).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Cronograma respeita a data fim (Priority: P1)

Como estudante, ao criar ou editar um cronograma cíclico informando uma data de início e uma data fim, quero que as sessões sejam projetadas somente dentro desse intervalo, para que o cronograma não invada semanas ou meses que eu não planejei.

**Why this priority**: É a correção do bug relatado. Sem ela, o calendário fica poluído com sessões infinitas, conflitos falsos com outros cronogramas e o usuário perde a confiança no planejamento.

**Independent Test**: Criar um cronograma de 15/12/2026 a 31/12/2026, navegar no calendário para janeiro e fevereiro de 2027 e verificar que nenhuma sessão desse cronograma aparece após 31/12/2026.

**Acceptance Scenarios**:

1. **Given** um cronograma ativo com data de início 15/12/2026 e data fim 31/12/2026, **When** o usuário navega no calendário até janeiro de 2027, **Then** nenhuma sessão desse cronograma é exibida após 31/12/2026.
2. **Given** um cronograma ativo com data fim 31/12/2026, **When** o usuário consulta o calendário de dezembro de 2026, **Then** todas as datas disponíveis entre o início e 31/12/2026 (inclusive) possuem as sessões previstas.
3. **Given** um cronograma existente com data fim 31/12/2026 e sessões futuras pendentes, **When** o usuário antecipa a data fim para 24/12/2026, **Then** as sessões pendentes entre 25/12 e 31/12 são removidas e as sessões já encerradas (concluídas ou não concluídas) permanecem intactas.
4. **Given** um cronograma existente com data fim 31/12/2026, **When** o usuário estende a data fim para 31/01/2027, **Then** o sistema projeta as sessões adicionais até 31/01/2027 continuando a rotação da fila de onde ela parou.
5. **Given** que o usuário informa uma data fim anterior à data de início, **When** tenta salvar, **Then** o sistema impede o salvamento e exibe uma mensagem clara.

---

### User Story 2 - Slots com horário e conteúdo integrados (Priority: P2)

Como estudante, quero configurar cada slot informando no mesmo lugar o horário (início e fim) e o tópico que será estudado naquele horário, para enxergar exatamente o que vou estudar e quando.

**Why this priority**: Elimina a configuração em blocos separados (janelas de horário x fila de tópicos), que é a principal fonte de confusão no formulário atual.

**Independent Test**: Criar um cronograma com um único dia disponível contendo dois slots (19:00–20:00 Tópico A; 20:15–21:00 Tópico B) e verificar no calendário que cada tópico aparece exatamente no horário definido.

**Acceptance Scenarios**:

1. **Given** o formulário de cronograma aberto, **When** o usuário adiciona um slot, **Then** o mesmo item permite definir hora de início, hora de fim, indicação de "cruza meia-noite" e o conteúdo (tópico) daquele slot.
2. **Given** um slot com horário 19:00–20:30 e tópico "Direito Constitucional – Art. 5º", **When** o cronograma é salvo, **Then** a sessão projetada aparece no calendário com esse tópico das 19:00 às 20:30.
3. **Given** um slot com hora de fim menor ou igual à hora de início e sem a indicação "cruza meia-noite", **When** o usuário tenta salvar, **Then** o sistema bloqueia e indica qual slot está inválido.
4. **Given** dois slots do mesmo dia com horários sobrepostos, **When** o usuário tenta salvar, **Then** o sistema bloqueia e indica os slots em conflito.

---

### User Story 3 - Cada dia da semana com sua própria fila (Priority: P2)

Como estudante, quero definir para cada dia da semana a sua própria lista de slots (quantidade, horários e conteúdos), porque minha disponibilidade e foco variam entre os dias.

**Why this priority**: Atende rotinas reais (dias úteis curtos, fins de semana longos) e substitui a configuração global de "dias disponíveis" + "slots por dia".

**Independent Test**: Configurar segunda-feira com 1 slot (19:00–20:30) e sábado com 3 slots (08:00–09:30, 10:00–11:30, 14:00–15:30), sem slots nos demais dias; verificar no calendário que segundas exibem 1 sessão, sábados exibem 3 e os demais dias nenhuma.

**Acceptance Scenarios**:

1. **Given** o formulário de cronograma, **When** o usuário seleciona um dia da semana, **Then** visualiza e edita apenas a fila de slots daquele dia.
2. **Given** um dia da semana sem nenhum slot configurado, **When** o cronograma é projetado, **Then** esse dia é considerado indisponível e não recebe sessões.
3. **Given** a fila de segunda-feira já configurada, **When** o usuário deseja aplicar a mesma configuração a outros dias, **Then** pode copiar a fila de um dia para um ou mais dias em uma única ação.
4. **Given** um cronograma com rotação por dia, **When** a fila de um dia é percorrida, **Then** os slots do dia atuam como um modelo semanal fixo (o mesmo tópico ocorre no mesmo horário toda semana em cada ocorrência daquele dia).
5. **Given** que nenhum dia da semana possui slots, **When** o usuário tenta salvar, **Then** o sistema bloqueia e informa que ao menos um dia precisa de ao menos um slot.

---

### User Story 4 - Migração transparente de cronogramas existentes (Priority: P3)

Como estudante que já possui cronogramas criados no formato anterior, quero que eles continuem funcionando no novo formato sem que eu perca histórico ou precise recriá-los.

**Why this priority**: Garante continuidade e respeita a imutabilidade histórica, mas só é relevante para dados já existentes.

**Independent Test**: Com um cronograma criado no formato antigo (fila global + janelas globais + horizonte em dias), abrir o formulário de edição após a atualização e verificar que os dias, horários, tópicos e uma data fim equivalente estão preenchidos, e que o histórico de sessões permanece idêntico.

**Acceptance Scenarios**:

1. **Given** um cronograma antigo com dias disponíveis seg–sex, 1 janela 19:00–20:30 e fila [A, B, C], **When** o usuário abre a edição após a atualização, **Then** cada dia seg–sex exibe um slot 19:00–20:30 com a fila de tópicos equivalente à configuração anterior.
2. **Given** um cronograma antigo, **When** é convertido, **Then** recebe uma data fim igual à data da última sessão já projetada (ou data de início + horizonte, o que for maior) e nenhuma sessão nova é criada além dela.
3. **Given** um cronograma antigo com sessões concluídas e não concluídas, **When** é convertido, **Then** 100% dessas sessões permanecem inalteradas.

---

### Edge Cases

- **Data fim igual à data de início**: permitido; o cronograma ocupa apenas aquele dia (se for um dia com slots).
- **Data fim no passado em cronograma existente**: ao salvar, todas as sessões pendentes futuras são removidas; o histórico permanece; o usuário é avisado de que o cronograma não terá sessões futuras.
- **Intervalo maior que o limite permitido**: o sistema bloqueia datas fim que excedam 1 ano após a data de início e informa o limite.
- **Estratégia "Empurrar fila" perto da data fim**: sessões que seriam empurradas para depois da data fim não são criadas; o usuário é informado de quantos itens ficaram fora do período.
- **Estratégia "Reabsorver no ciclo" sem slot livre até a data fim**: o tópico é registrado como não concluído e o usuário é informado de que não há slot disponível dentro do período.
- **Exceção de calendário "Extra" (dia liberado) em dia da semana sem slots**: [premissa] o dia extra utiliza a fila do dia da semana correspondente; se esse dia não tiver slots, o usuário deve escolher de qual dia copiar a fila ao cadastrar a exceção.
- **Exceção de calendário fora do intervalo início–fim**: é aceita, mas não produz efeito; o formulário sinaliza que está fora do período.
- **Slot que cruza meia-noite no último dia**: a sessão é criada normalmente, pois começa dentro do período, mesmo terminando no dia seguinte à data fim.
- **Tópico do slot se torna Dominado ou é arquivado**: o slot permanece configurado, mas deixa de gerar sessões futuras enquanto o tópico estiver inelegível (comportamento atual mantido).
- **Cronograma pausado e reativado após a data fim**: nenhuma sessão é gerada; o usuário é orientado a estender a data fim.

## Requirements *(mandatory)*

### Functional Requirements

**Data fim e limite do período (correção do bug)**

- **FR-001**: O sistema DEVE exigir, para todo cronograma cíclico, uma **data fim** (inclusiva), substituindo o campo "Horizonte" em quantidade de dias.
- **FR-002**: O sistema DEVE validar que a data fim é maior ou igual à data de início e no máximo 1 ano após a data de início.
- **FR-003**: O sistema NÃO DEVE gerar, exibir ou manter sessões pendentes de um cronograma em datas posteriores à sua data fim, independentemente do período navegado no calendário.
- **FR-004**: Ao salvar um cronograma, o sistema DEVE projetar as sessões de todas as datas disponíveis entre a data âncora (data de início ou hoje, o que for maior) e a data fim.
- **FR-005**: Ao antecipar a data fim, o sistema DEVE remover apenas as sessões pendentes posteriores à nova data fim, preservando 100% das sessões encerradas.
- **FR-006**: Ao estender a data fim, o sistema DEVE projetar as novas sessões continuando a rotação de onde ela parou, sem alterar sessões já existentes no período anterior.
- **FR-007**: O sistema DEVE exibir, na listagem e na pré-visualização do cronograma, o período "início – fim".
- **FR-008**: O formulário DEVE sugerir uma data fim padrão de 4 semanas após a data de início ao criar um novo cronograma.

**Slots integrados (horário + conteúdo)**

- **FR-009**: Cada slot DEVE conter, em um único item editável: hora de início, hora de fim, indicação "cruza meia-noite" e o tópico a ser estudado.
- **FR-010**: O sistema DEVE validar que, para cada slot, a hora de fim é posterior à hora de início, exceto quando marcado "cruza meia-noite".
- **FR-011**: O sistema DEVE impedir slots com horários sobrepostos dentro do mesmo dia da semana.
- **FR-012**: Somente tópicos do plano vinculado PODEM ser atribuídos a slots; por padrão, o formulário DEVE sugerir apenas tópicos elegíveis do Bloco Principal (80/20), permitindo incluir opcionalmente tópicos de Baixo Risco.
- **FR-013**: O usuário DEVE poder reordenar, duplicar e remover slots de um dia.

**Fila por dia da semana**

- **FR-014**: O sistema DEVE permitir configurar, para cada dia da semana (segunda a domingo), uma fila própria de slots, com quantidade, horários e tópicos independentes dos demais dias.
- **FR-015**: Um dia da semana sem slots DEVE ser tratado como indisponível; os campos globais "dias disponíveis" e "slots por dia" DEVEM deixar de existir no formulário.
- **FR-016**: O usuário DEVE poder copiar a fila de um dia para um ou mais outros dias em uma única ação.
- **FR-017**: O sistema DEVE projetar as sessões de cada data usando exclusivamente a fila do respectivo dia da semana, seguindo a regra de rotação definida em User Story 3, cenário 4.
- **FR-018**: O cronograma DEVE exigir ao menos um dia com ao menos um slot contendo tópico elegível para poder ser salvo como ativo.

**Integridade e compatibilidade**

- **FR-019**: Toda alteração (data fim, slots, filas) DEVE recalcular exclusivamente as sessões futuras pendentes do cronograma editado, sem afetar sessões encerradas nem outros cronogramas.
- **FR-020**: As exceções de calendário (Folga/Extra), a detecção de conflitos de horário entre cronogramas e as 3 estratégias de reagendamento DEVEM continuar funcionando, respeitando a data fim como limite.
- **FR-021**: Cronogramas existentes DEVEM ser convertidos automaticamente para o novo formato conforme User Story 4, sem perda de histórico.
- **FR-022**: Para um mesmo estado de cronograma, filas e calendário, a projeção DEVE ser 100% determinística e reproduzível.

### Key Entities *(include if feature involves data)*

- **Cronograma Cíclico**: agenda nomeada vinculada a um plano. Passa a conter: nome, plano, status, data de início, **data fim**, fuso horário, exceções de calendário e um conjunto de **Filas Diárias**. Deixa de conter "dias disponíveis", "slots por dia", "janelas de horário globais" e "horizonte em dias".
- **Fila Diária**: configuração de um dia da semana dentro de um cronograma. Contém a lista ordenada de **Slots** daquele dia. Um dia sem slots é indisponível.
- **Slot**: unidade de estudo de uma fila diária. Contém posição na fila, hora de início, hora de fim, indicação "cruza meia-noite" e o tópico associado.
- **Sessão Agendada**: evento concreto no calendário gerado a partir de um slot em uma data dentro do período início–fim. Mantém estados `PENDENTE`, `CONCLUIDO` e `NAO_CONCLUIDO`; sessões encerradas são imutáveis.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 0 sessões de um cronograma aparecem no calendário após a sua data fim, em qualquer período navegado (validado navegando até 12 meses à frente).
- **SC-002**: Após antecipar a data fim, 100% das sessões encerradas permanecem idênticas e 100% das pendentes posteriores à nova data fim deixam de existir.
- **SC-003**: Um usuário consegue configurar um cronograma com rotinas diferentes para dias úteis e fim de semana em menos de 3 minutos.
- **SC-004**: Em teste de usabilidade, pelo menos 9 de 10 usuários identificam corretamente, apenas olhando o formulário, qual tópico será estudado em qual horário de um determinado dia.
- **SC-005**: 100% dos cronogramas existentes são convertidos sem perda de sessões encerradas e abrem corretamente no novo formulário.
- **SC-006**: O formulário permanece totalmente operável em telas móveis (largura de 360 px) sem rolagem horizontal.

## Assumptions

- A data fim é **obrigatória**; cronogramas sem término (indefinidos) não são suportados nesta versão, pois o comportamento indefinido é justamente o problema relatado.
- O limite máximo do período é de 1 ano (alinhado ao limite atual de consulta do calendário); a sugestão padrão de 4 semanas espelha o horizonte padrão anterior (28 dias).
- A data fim é inclusiva (sessões do próprio dia da data fim são geradas).
- O fuso horário continua sendo configurado por cronograma, como hoje.
- A conversão de cronogramas antigos replica a fila global e as janelas globais em cada dia disponível anterior; a correspondência exata da rotação depende da resposta à clarificação de User Story 3.
- As exceções de calendário continuam sendo cadastradas por data e permanecem no mesmo formulário.
- As regras de elegibilidade de tópicos (Dominado/Arquivado excluídos da projeção) permanecem as da especificação 001.

## Conformidade Constitucional

| Princípio | Verificação |
|-----------|-------------|
| I. Separação origem do plano x execução | A mudança atua apenas na configuração do cronograma e na projeção; o contrato canônico do plano não é alterado. ✅ |
| II. Hierarquia Pareto 80/20 | A sugestão padrão de tópicos para slots continua priorizando o Bloco Principal; Baixo Risco é opcional (FR-012). ✅ |
| III. Integridade do ciclo e resiliência | As 3 estratégias permanecem, agora limitadas pela data fim (FR-020); imutabilidade histórica preservada (FR-005, FR-019, FR-021); projeção determinística (FR-022). ✅ |
| IV. Métricas determinísticas | KPIs continuam derivados do histórico imutável; nenhuma sessão encerrada é alterada. ✅ |
| V. MVP enxuto e mobile-first | Remove campos redundantes (horizonte em dias, slots por dia, janelas separadas) e exige operabilidade em 360 px (SC-006). ✅ |

