import { z } from "zod";

const HH_MM_REGEX = /^([01]\d|2[0-3]):[0-5]\d$/;
const ISO_DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

export const dayOfWeekIsoSchema = z.enum([
  "MONDAY",
  "TUESDAY",
  "WEDNESDAY",
  "THURSDAY",
  "FRIDAY",
  "SATURDAY",
  "SUNDAY",
]);

export const calendarExceptionTypeSchema = z.enum(["BLOCKED", "AVAILABLE"]);

export const slotWindowSchema = z
  .object({
    slotIndex: z.number().int().min(0),
    startTime: z
      .string()
      .regex(HH_MM_REGEX, "Informe a hora de início no formato HH:mm."),
    endTime: z
      .string()
      .regex(HH_MM_REGEX, "Informe a hora de fim no formato HH:mm."),
    crossesMidnight: z.boolean().default(false),
  })
  .superRefine((val, ctx) => {
    if (!val.crossesMidnight && val.endTime <= val.startTime) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ["endTime"],
        message:
          "Hora de fim deve ser maior que o início (ou marque 'Cruza meia-noite').",
      });
    }
    if (val.crossesMidnight && val.endTime === val.startTime) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ["endTime"],
        message: "Hora de fim não pode ser igual à hora de início.",
      });
    }
  });

export const calendarExceptionSchema = z.object({
  exceptionDate: z
    .string()
    .regex(ISO_DATE_REGEX, "Informe a data no formato AAAA-MM-DD."),
  exceptionType: calendarExceptionTypeSchema,
  reason: z
    .string()
    .trim()
    .max(160, "O motivo deve ter no máximo 160 caracteres.")
    .optional()
    .nullable(),
});

export const scheduleFormSchema = z
  .object({
    planId: z.string().min(1, "Selecione um plano de estudos."),
    name: z
      .string()
      .trim()
      .min(1, "Informe o nome do cronograma.")
      .max(120, "O nome deve ter no máximo 120 caracteres."),
    startDate: z
      .string()
      .regex(ISO_DATE_REGEX, "Informe uma data de início válida."),
    timezone: z
      .string()
      .trim()
      .min(1, "Informe o fuso horário IANA.")
      .max(64, "Fuso horário inválido."),
    availableDaysOfWeek: z
      .array(dayOfWeekIsoSchema)
      .min(1, "Selecione ao menos um dia da semana disponível."),
    slotsPerDay: z.coerce
      .number({ invalid_type_error: "Informe um número inteiro." })
      .int("Informe um número inteiro.")
      .min(1, "Mínimo de 1 slot por dia.")
      .max(12, "Máximo de 12 slots por dia."),
    slotWindows: z
      .array(slotWindowSchema)
      .min(1, "Configure ao menos uma janela de horário."),
    cycleTopicIds: z
      .array(z.string().min(1))
      .min(1, "Inclua ao menos um tópico na fila circular do ciclo."),
    calendarExceptions: z.array(calendarExceptionSchema).default([]),
    projectionHorizonDays: z.coerce
      .number({ invalid_type_error: "Informe um número inteiro." })
      .int("Informe um número inteiro.")
      .min(7, "Horizonte mínimo de 7 dias.")
      .max(90, "Horizonte máximo de 90 dias.")
      .default(28),
  })
  .superRefine((val, ctx) => {
    if (val.slotWindows.length !== val.slotsPerDay) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ["slotWindows"],
        message: `Configure exatamente ${val.slotsPerDay} janela(s) de horário.`,
      });
    }
    const seenDates = new Set<string>();
    val.calendarExceptions.forEach((ex, idx) => {
      if (seenDates.has(ex.exceptionDate)) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ["calendarExceptions", idx, "exceptionDate"],
          message: "Não é permitido cadastrar duas exceções na mesma data.",
        });
      }
      seenDates.add(ex.exceptionDate);
    });
  });

export const editSessionPeriodSchema = z
  .object({
    startDate: z
      .string()
      .regex(ISO_DATE_REGEX, "Informe a data de início válida."),
    startTime: z
      .string()
      .regex(HH_MM_REGEX, "Informe a hora de início no formato HH:mm."),
    endDate: z.string().regex(ISO_DATE_REGEX, "Informe a data de fim válida."),
    endTime: z
      .string()
      .regex(HH_MM_REGEX, "Informe a hora de fim no formato HH:mm."),
  })
  .superRefine((val, ctx) => {
    const start = new Date(`${val.startDate}T${val.startTime}:00`);
    const end = new Date(`${val.endDate}T${val.endTime}:00`);
    if (
      Number.isNaN(start.getTime()) ||
      Number.isNaN(end.getTime()) ||
      end.getTime() <= start.getTime()
    ) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ["endTime"],
        message:
          "A data/hora de fim prevista deve ser posterior à data/hora de início.",
      });
    }
  });

export type ScheduleFormValues = z.infer<typeof scheduleFormSchema>;
export type EditSessionPeriodValues = z.infer<typeof editSessionPeriodSchema>;
