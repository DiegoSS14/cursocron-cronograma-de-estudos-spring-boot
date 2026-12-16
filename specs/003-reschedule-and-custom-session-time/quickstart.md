# Quickstart & Validação: Reagendamento Flexível e Horário Personalizado

## Cenários de Teste End-to-End

1. **Opção 1 — Jogar para o próximo dia com horário personalizado + aviso de conflito**:
   - Abrir uma sessão pendente e marcar como "Não concluído".
   - Selecionar a opção de jogar para o próximo dia.
   - Verificar que o modal exibe os horários já ocupados no dia seguinte (ex.: `19:00 - 20:00 • Direito Constitucional`).
   - Informar um horário conflitante e confirmar que aparece um aviso discreto (sem bloquear).
   - Confirmar e verificar no calendário que a sessão foi adicionada ao próximo dia no horário escolhido, sem alterar os demais dias.

2. **Opção 2 — Manter como está**:
   - Marcar como "Não concluído" com `KEEP_AS_IS`.
   - Verificar que apenas o status mudou e o calendário futuro permanece intacto.

3. **Opção 3 — Empurrar fila em cascata estendendo a `endDate`**:
   - Em um cronograma com todos os dias até a `endDate` preenchidos, marcar uma sessão como "Não concluído" e escolher empurrar a fila.
   - Verificar que todas as sessões futuras foram deslocadas e que a `endDate` do cronograma foi estendida automaticamente para comportar a última sessão.

4. **Edição de horário no calendário**:
   - Clicar em uma sessão `PENDENTE` no calendário, alterar o horário de início/fim e salvar.
   - Recarregar a página e confirmar que o novo horário persistiu.
