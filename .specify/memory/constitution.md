<!--
Sync Impact Report
==================
Version change: (template inicial) -> 1.0.0
Rationale: Ratificação inicial da constituição do projeto CursoCron com os 5 princípios fundamentais, limites do contrato canônico, portões de qualidade e regras de governança.

Modified principles:
- [PRINCIPLE_1_NAME] -> I. Separação Estrita entre Origem do Plano e Execução Diária (Preparação para IA Futura)
- [PRINCIPLE_2_NAME] -> II. Hierarquia Visual e de Domínio (Pareto 80/20)
- [PRINCIPLE_3_NAME] -> III. Integridade do Cronograma Cíclico e Resiliência a Imprevistos
- [PRINCIPLE_4_NAME] -> IV. Consistência Determinística de Métricas e KPIs
- [PRINCIPLE_5_NAME] -> V. Escopo Estrito de MVP e Experiência Mobile-First

Added sections:
- Contrato Canônico de Dados e Limites Arquiteturais
- Fluxo de Desenvolvimento e Portões de Qualidade
- Governança

Removed sections:
- Nenhuma

Follow-up TODOs:
- Nenhum placeholder diferido. Remover este bloco de comentário HTML antes de realizar o commit final da constituição.
-->

# Constituição do CursoCron

## Princípios Fundamentais

### I. Separação Estrita entre Origem do Plano e Execução Diária (Preparação para IA Futura)

O domínio de **Criação e Importação de Planos e Tópicos** DEVE ser completamente desacoplado do domínio de **Execução Diária e Cronograma Cíclico**.

- Todo plano de estudos DEVE ser representado por um contrato estruturado único e versionável: `Plano` → `Matérias/Tópicos`, contendo obrigatoriamente os atributos `Bloco` (`Principal` ou `Baixo Risco`), `Prioridade` (`Alta`, `Média` ou `Baixa`), `Ação Recomendada` e `Meta de Questões`.
- No MVP, a população desse contrato DEVE ocorrer exclusivamente via cadastro e edição manual.
- As camadas de domínio e persistência DEVEM consumir o contrato estruturado de forma completamente agnóstica à origem, tratando planos cadastrados manualmente ou futuramente gerados por agente/chat de IA a partir de editais de forma idêntica.
- O motor de ciclos, o cálculo de métricas e a tela de execução diária NÃO DEVEM depender de campos, estados ou fluxos exclusivos do cadastro manual, permitindo a futura introdução de produtores baseados em IA sem refatoração desses módulos.

**Racional**: Isolar o produtor do plano do motor de execução permite evoluir a criação de planos (de entrada manual para geração assistida por IA a partir de editais) sem reescrever o núcleo operacional de estudos.

### II. Hierarquia Visual e de Domínio (Pareto 80/20)

Todo plano de estudos DEVE particionar seus tópicos em exatamente dois grupos semanticamente distintos e mutuamente exclusivos, que NÃO DEVEM ser misturados em listas operacionais, ordenações ou metas principais:

- **Bloco Principal (80/20)**: contém os tópicos decisivos de maior impacto na pontuação da prova, obrigatoriamente ordenados por impacto/prioridade e apresentados com destaque visual primário.
- **Bloco Secundário ("Baixo Risco / Consulta Pontual")**: contém os tópicos acessórios ou de rede de segurança, obrigatoriamente exibidos abaixo do Bloco Principal com hierarquia visual discreta e isolados das metas principais por padrão.
- Qualquer filtro, relatório ou tela de acompanhamento DEVE preservar explicitamente essa separação, impedindo que tópicos de Baixo Risco diluam o foco ou distorçam o acompanhamento do bloco decisivo.

**Racional**: A eficácia da metodologia Pareto 80/20 depende de manter visível e protegida a fronteira entre o núcleo de alto retorno em pontos e os assuntos periféricos de consulta pontual.

### III. Integridade do Cronograma Cíclico e Resiliência a Imprevistos

A rotina de estudos DEVE ser orientada por sessões curtas vinculadas a um ciclo rotativo associado a um calendário.

- Quando um dia ou sessão programada não for concluído, o motor de agendamento DEVE suportar explicitamente exatamente três estratégias determinísticas:
  1. **Empurrar fila**: deslocar em `+1 dia` em cascata toda a previsão futura a partir da pendência.
  2. **Reabsorver no ciclo (Fila Circular)**: realocar o tópico pendente no próximo slot disponível do ciclo sem quebrar datas-alvo futuras já definidas.
  3. **Manter como está**: registrar o item como `Não concluído` no histórico sem alterar o cronograma futuro.
- Para um mesmo estado de calendário, ciclo e estratégia escolhida, o resultado do reagendamento DEVE ser 100% determinístico e reproduzível.
- **Imutabilidade Histórica (INEGOCIÁVEL)**: nenhuma operação de reagendamento, reordenação de ciclo ou alteração de estratégia PODE apagar, sobrescrever ou corromper o histórico real de execuções passadas (sejam sessões concluídas ou registradas como não concluídas).

**Racional**: Imprevistos são inevitáveis na preparação para concursos; oferecer estratégias claras e não destrutivas evita o abandono do plano e preserva a integridade dos dados históricos.

### IV. Consistência Determinística de Métricas e KPIs

Os indicadores de topo da aplicação — `Meta Total de Questões`, `Questões Realizadas`, `Progresso Geral (%)` e `Média de Acertos (%)` — DEVEM ser sempre derivados de forma determinística a partir dos registros reais de estudo nos tópicos e das metas definidas no contrato do plano.

- É PROIBIDO permitir edição manual direta e desconexa de valores agregados de KPIs ou persistir totais paralelos sem derivação verificável a partir dos registros de execução.
- A agregação dos KPIs DEVE respeitar o isolamento padrão do Bloco Principal (80/20) definido no Princípio II, deixando explícito qualquer recorte exibido ao usuário.
- Casos de borda — incluindo ausência de registros, `Questões Realizadas = 0` ou `Meta Total de Questões = 0` — DEVEM produzir resultados seguros e determinísticos, proibindo divisão por zero, `NaN` ou porcentagens inválidas.

**Racional**: Garantir uma única fonte de verdade assegura confiabilidade absoluta nos indicadores utilizados pelo candidato para ajustar sua estratégia de preparação.

### V. Escopo Estrito de MVP e Experiência Mobile-First

O MVP DEVE concentrar-se exclusivamente no planejamento manual estruturado, execução diária orientada por ciclo Pareto 80/20, resiliência de cronograma e acompanhamento determinístico de métricas.

- Funcionalidades de chat com IA, busca automática de editais e geração automática de planos estão EXPLICITAMENTE FORA DO ESCOPO do MVP e NÃO DEVEM ser implementadas nesta fase; apenas o contrato padronizado de entrada (Princípio I) DEVE nascer preparado para suportá-las futuramente.
- Toda a aplicação DEVE ser projetada com abordagem responsiva **mobile-first**, priorizando simplicidade operacional, uso rápido com poucos toques em telas móveis e clareza visual equivalente em desktop.
- Recursos acessórios, configurações excessivas ou abstrações especulativas que não contribuam diretamente para a execução diária do ciclo DEVEM ser rejeitados (YAGNI).

**Racional**: Reduzir a fricção no uso diário em celular e desktop aumenta a consistência de estudo e garante entrega enxuta sem antecipar complexidade de IA fora do MVP.

## Contrato Canônico de Dados e Limites Arquiteturais

Para assegurar a aplicabilidade prática dos Princípios I a V em todas as especificações e planos técnicos:

- **Contrato Canônico do Plano**: toda representação de plano que cruze a fronteira entre criação/importação e execução DEVE conter, para cada matéria/tópico, identificador estável, nome da matéria/tópico, `Bloco` (`Principal` | `Baixo Risco`), `Prioridade` (`Alta` | `Média` | `Baixa`), `Ação Recomendada` e `Meta de Questões` (inteiro não negativo).
- **Fronteira de Camadas**: produtores de plano (interface manual no MVP; futuros adaptadores de IA/importação) escrevem exclusivamente no contrato canônico; o motor de ciclo rotativo, o registrador de execuções e o calculador de KPIs leem exclusivamente desse contrato e do log imutável de execuções.
- **Limites Explícitos de MVP**:
  - **Dentro do MVP**: cadastro e edição manual de planos/matérias/tópicos conforme o contrato canônico; visualização separada em Bloco Principal (80/20) e Bloco Secundário (Baixo Risco); cronograma cíclico em sessões curtas com as 3 estratégias de tratamento de dias não concluídos; histórico imutável de sessões e questões; KPIs derivados deterministicamente; interface web responsiva mobile-first.
  - **Fora do MVP**: chat com IA, busca/raspagem automática de editais, geração automática de planos por IA e integrações externas não essenciais ao fluxo manual.

## Fluxo de Desenvolvimento e Portões de Qualidade

Todas as especificações, planos de implementação e entregas de código DEVEM cumprir os seguintes portões antes de serem considerados concluídos:

- **Portão Constitucional**: toda especificação (`/speckit-specify`) e plano técnico (`/speckit-plan`) DEVE incluir verificação explícita de conformidade com os 5 Princípios Fundamentais.
- **Testes Determinísticos de Domínio**: o motor de cronograma cíclico (incluindo as 3 estratégias para dias não concluídos e a preservação do histórico passado) e o motor de cálculo de KPIs DEVEM ser cobertos por testes automatizados de unidade para cenários nominais e casos de borda.
- **Testes de Contrato e Desacoplamento**: testes de contrato DEVEM validar que o motor de execução e o cálculo de métricas operam corretamente sobre qualquer instância válida do contrato canônico, sem acoplamento a fluxos ou estados de formulários manuais.
- **Validação Mobile-First**: fluxos críticos (visualização Pareto 80/20, execução da sessão do dia, registro de questões e tratamento de sessão não concluída) DEVEM ser verificados em viewports mobile e desktop quanto à usabilidade, legibilidade e rapidez de operação.

## Governança

Esta Constituição prevalece sobre todas as demais decisões de produto, especificações, planos técnicos e convenções de implementação do projeto CursoCron.

- **Procedimento de Emenda**: qualquer alteração nesta Constituição DEVE documentar a motivação da mudança, listar o impacto sobre especificações, contratos e código existentes, apresentar plano de migração quando aplicável e receber aprovação explícita antes da adoção.
- **Política de Versionamento (SemVer `MAJOR.MINOR.PATCH`)**:
  - `MAJOR`: remoção ou redefinição incompatível de princípios fundamentais, do contrato canônico ou de invariantes de domínio (como a separação Pareto ou a imutabilidade histórica).
  - `MINOR`: adição de novo princípio, nova seção normativa ou expansão material de regras existentes.
  - `PATCH`: esclarecimentos de redação, correções tipográficas ou refinamentos sem alteração de efeito normativo.
- **Revisão de Conformidade**: todas as revisões de especificações, planos e pull requests DEVEM validar o cumprimento integral desta Constituição; qualquer desvio justificado por necessidade técnica excepcional DEVE ser registrado na tabela `Complexity Tracking` do plano de implementação antes da codificação.

**Version**: 1.0.0 | **Ratified**: 2026-12-15 | **Last Amended**: 2026-12-15
