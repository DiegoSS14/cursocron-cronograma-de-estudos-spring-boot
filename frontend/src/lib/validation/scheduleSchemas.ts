import { z } from "zod";
import type { DayOfWeekIso } from "@/lib/api/types";

const HH_MM_REGEX = /^([01]\d|2[0-3]):[0-5]\d$/;
const ISO_DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

export const ALL_DAYS_OF_WEEK_ISO: readonly DayOfWeekIso[] = [
  "MONDAY",
  "TUESDAY",
  "WEDNESDAY",
  "THURSDAY",
  "FRIDAY",
  "SATURDAY",
  "SUNDAY",
] as const;

export const MAX_SLOTS_PER_DAY = 12;

export function isValidIsoDate(value: string): boolean {
  if (!ISO_DATE_REGEX.test(value)) return false;
  const [y, m, d] = value.split("-").map(Number);
  const dt = new Date(Date.UTC(y, m - 1, d));
  return (
    dt.getUTCFullYear() === y &&
    dt.getUTCMonth() === m - 1 &&
    dt.getUTCDate() === d
  );
}

export function addDaysIso(isoDate: string, days: number): string {
  if (!isValidIsoDate(isoDate)) return isoDate;
  const [y, m, d] = isoDate.split("-").map(Number);
  const dt = new Date(Date.UTC(y, m - 1, d + days, 12, 0, 0));
  const year = String(dt.getUTCFullYear()).padStart(4, "0");
  const month = String(dt.getUTCMonth() + 1).padStart(2, "0");
  const day = String(dt.getUTCDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export function addYearsClampedIso(isoDate: string, years: number): string {
  if (!isValidIsoDate(isoDate)) return isoDate;
  const [y, m, d] = isoDate.split("-").map(Number);
  const targetYear = y + years;
  const maxDayInMonth = new Date(Date.UTC(targetYear, m, 0)).getUTCDate();
  const clampedDay = Math.min(d, maxDayInMonth);
  return `${String(targetYear).padStart(4, "0")}-${String(m).padStart(2, "0")}-${String(clampedDay).padStart(2, "0")}`;
}

export function isoDateToDayOfWeekIso(isoDate: string): DayOfWeekIso | null {
  if (!isValidIsoDate(isoDate)) return null;
  const [y, m, d] = isoDate.split("-").map(Number);
  const utcDay = new Date(Date.UTC(y, m - 1, d, 12, 0, 0)).getUTCDay(); // 0=Sun..6=Sat
  const isoIndex = utcDay === 0 ? 6 : utcDay - 1;
  return ALL_DAYS_OF_WEEK_ISO[isoIndex] ?? null;
}

function parseMinutesOfDay(hhmm: string): number {
  const [h, m] = hhmm.split(":").map(Number);
  return h * 60 + m;
}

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

export const daySlotSchema = z
  .object({
    startTime: z
      .string()
      .regex(HH_MM_REGEX, "Informe a hora de início no formato HH:mm."),
    endTime: z
      .string()
      .regex(HH_MM_REGEX, "Informe a hora de fim no formato HH:mm."),
    crossesMidnight: z.boolean().default(false),
    topicId: z.string().trim().min(1, "Selecione o tópico deste slot."),
  })
  .superRefine((val, ctx) => {
    if (!HH_MM_REGEX.test(val.startTime) || !HH_MM_REGEX.test(val.endTime)) {
      return;
    }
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

export const weekDaySlotsSchema = z
  .object({
    dayOfWeek: dayOfWeekIsoSchema,
    slots: z
      .array(daySlotSchema)
      .max(
        MAX_SLOTS_PER_DAY,
        `Cada dia da semana pode ter no máximo ${MAX_SLOTS_PER_DAY} slots.`
      ),
  })
  .superRefine((val, ctx) => {
    for (let i = 0; i < val.slots.length; i++) {
      const a = val.slots[i];
      if (!HH_MM_REGEX.test(a.startTime) || !HH_MM_REGEX.test(a.endTime)) {
        continue;
      }
      const aStart = parseMinutesOfDay(a.startTime);
      const aEnd =
        parseMinutesOfDay(a.endTime) + (a.crossesMidnight ? 24 * 60 : 0);

      for (let j = i + 1; j < val.slots.length; j++) {
        const b = val.slots[j];
        if (!HH_MM_REGEX.test(b.startTime) || !HH_MM_REGEX.test(b.endTime)) {
          continue;
        }
        const bStart = parseMinutesOfDay(b.startTime);
        const bEnd =
          parseMinutesOfDay(b.endTime) + (b.crossesMidnight ? 24 * 60 : 0);

        if (aStart < bEnd && bStart < aEnd) {
          ctx.addIssue({
            code: z.ZodIssueCode.custom,
            path: ["slots", j, "startTime"],
            message: `Horário sobreposto entre o slot ${i + 1} e o slot ${j + 1}.`,
          });
        }
      }
    }
  });

export const calendarExceptionSchema = z.object({
  exceptionDate: z
    .string()
    .refine(isValidIsoDate, "Informe a data no formato AAAA-MM-DD."),
  exceptionType: calendarExceptionTypeSchema,
  reason: z
    .string()
    .trim()
    .max(160, "O motivo deve ter no máximo 160 caracteres.")
    .optional()
    .nullable(),
  sourceDayOfWeek: dayOfWeekIsoSchema.optional().nullable(),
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
      .refine(isValidIsoDate, "Informe uma data de início válida."),
    endDate: z.string().refine(isValidIsoDate, "Informe uma data fim válida."),
    timezone: z
      .string()
      .trim()
      .min(1, "Informe o fuso horário IANA.")
      .max(64, "Fuso horário inválido."),
    weekDays: z
      .array(weekDaySlotsSchema)
      .min(1, "Configure ao menos um dia da semana com ao menos um slot.")
      .max(7, "A semana deve conter no máximo 7 dias."),
    calendarExceptions: z.array(calendarExceptionSchema).default([]),
  })
  .superRefine((val, ctx) => {
    // 1. Validate startDate <= endDate <= startDate + 1 year
    if (isValidIsoDate(val.startDate) && isValidIsoDate(val.endDate)) {
      if (val.endDate < val.startDate) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ["endDate"],
          message: "A data fim deve ser maior ou igual à data de início.",
        });
      } else {
        const maxEndDate = addYearsClampedIso(val.startDate, 1);
        if (val.endDate > maxEndDate) {
          ctx.addIssue({
            code: z.ZodIssueCode.custom,
            path: ["endDate"],
            message:
              "O período máximo do cronograma é de 1 ano após a data de início.",
          });
        }
      }
    }

    // 2. Validate unique dayOfWeek and >= 1 total slot across the week
    const seenDays = new Set<DayOfWeekIso>();
    const populatedDays = new Set<DayOfWeekIso>();
    let totalSlots = 0;

    val.weekDays.forEach((wd, idx) => {
      if (seenDays.has(wd.dayOfWeek)) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ["weekDays", idx, "dayOfWeek"],
          message: "Cada dia da semana só pode aparecer uma vez.",
        });
      }
      seenDays.add(wd.dayOfWeek);
      if (wd.slots.length > 0) {
        populatedDays.add(wd.dayOfWeek);
        totalSlots += wd.slots.length;
      }
    });

    if (totalSlots === 0) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ["weekDays"],
        message:
          "Configure ao menos um dia da semana com ao menos um slot de estudo.",
      });
    }

    // 3. Validate unique exception dates & mandatory sourceDayOfWeek for AVAILABLE exceptions on empty weekdays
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

      if (ex.exceptionType === "AVAILABLE") {
        const exWeekday = isoDateToDayOfWeekIso(ex.exceptionDate);
        if (!ex.sourceDayOfWeek) {
          if (exWeekday && !populatedDays.has(exWeekday)) {
            ctx.addIssue({
              code: z.ZodIssueCode.custom,
              path: ["calendarExceptions", idx, "sourceDayOfWeek"],
              message:
                "Escolha de qual dia copiar os slots para liberar um dia extra sem fila própria.",
            });
          }
        } else if (!populatedDays.has(ex.sourceDayOfWeek)) {
          ctx.addIssue({
            code: z.ZodIssueCode.custom,
            path: ["calendarExceptions", idx, "sourceDayOfWeek"],
            message:
              "O dia de origem selecionado para o dia extra precisa ter ao menos um slot configurado.",
          });
        }
      }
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

export type DaySlotFormValues = z.infer<typeof daySlotSchema>;
export type WeekDaySlotsFormValues = z.infer<typeof weekDaySlotsSchema>;
export type ScheduleFormValues = z.infer<typeof scheduleFormSchema>;
export type EditSessionPeriodValues = z.infer<typeof editSessionPeriodSchema>;
