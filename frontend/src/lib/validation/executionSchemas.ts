import { z } from "zod";

const HH_MM_REGEX = /^([01]\d|2[0-3]):[0-5]\d$/;
const ISO_DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

export const resultingCheckInTopicStatusSchema = z.enum([
  "EM_ANDAMENTO",
  "DOMINADO",
]);

export const completeSessionFormSchema = z
  .object({
    startDate: z
      .string()
      .regex(ISO_DATE_REGEX, "Informe a data efetiva de início válida."),
    startTime: z
      .string()
      .regex(HH_MM_REGEX, "Informe a hora efetiva de início (HH:mm)."),
    endDate: z
      .string()
      .regex(ISO_DATE_REGEX, "Informe a data efetiva de fim válida."),
    endTime: z
      .string()
      .regex(HH_MM_REGEX, "Informe a hora efetiva de fim (HH:mm)."),
    questionsDone: z.coerce
      .number({ invalid_type_error: "Informe um número inteiro." })
      .int("Informe um número inteiro.")
      .min(0, "Questões feitas deve ser maior ou igual a zero."),
    questionsCorrect: z.coerce
      .number({ invalid_type_error: "Informe um número inteiro." })
      .int("Informe um número inteiro.")
      .min(0, "Questões certas deve ser maior ou igual a zero."),
    resultingTopicStatus: resultingCheckInTopicStatusSchema,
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
        message: "A data/hora de fim deve ser posterior à data/hora de início.",
      });
    }

    if (val.questionsCorrect > val.questionsDone) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ["questionsCorrect"],
        message: "Os acertos não podem exceder as questões feitas.",
      });
    }
  });

export type CompleteSessionFormValues = z.infer<
  typeof completeSessionFormSchema
>;

export const punctualCheckInFormSchema = completeSessionFormSchema;

export type PunctualCheckInFormValues = CompleteSessionFormValues;

export const rescheduleStrategySchema = z.enum(
  ["PUSH_QUEUE", "REABSORB_CIRCULAR", "KEEP_AS_IS"],
  {
    errorMap: () => ({
      message: "Selecione uma das 3 estratégias de reagendamento.",
    }),
  }
);

export const missSessionRequestSchema = z.object({
  strategy: rescheduleStrategySchema,
  referenceDate: z
    .string()
    .regex(
      ISO_DATE_REGEX,
      "Informe uma data de referência válida (YYYY-MM-DD)."
    )
    .optional(),
});

export type MissSessionRequestValues = z.infer<typeof missSessionRequestSchema>;
