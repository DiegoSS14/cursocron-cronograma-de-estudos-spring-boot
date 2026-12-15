import { z } from "zod";

export const paretoBlockSchema = z.enum(["PRINCIPAL", "BAIXO_RISCO"]);
export const topicPrioritySchema = z.enum(["ALTA", "MEDIA", "BAIXA"]);
export const topicStatusSchema = z.enum([
  "NAO_INICIADO",
  "EM_ANDAMENTO",
  "DOMINADO",
]);

export const planFormSchema = z.object({
  title: z
    .string()
    .trim()
    .min(1, "Informe o título do plano.")
    .max(160, "O título deve ter no máximo 160 caracteres."),
  targetExam: z
    .string()
    .trim()
    .min(1, "Informe o concurso ou banca alvo.")
    .max(160, "O concurso/banca deve ter no máximo 160 caracteres."),
});

export const createTopicFormSchema = z.object({
  block: paretoBlockSchema,
  subject: z
    .string()
    .trim()
    .min(1, "Informe a matéria.")
    .max(120, "A matéria deve ter no máximo 120 caracteres."),
  title: z
    .string()
    .trim()
    .min(1, "Informe o assunto ou tópico.")
    .max(240, "O assunto deve ter no máximo 240 caracteres."),
  priority: topicPrioritySchema,
  recommendedAction: z
    .string()
    .trim()
    .min(1, "Descreva a ação recomendada para este tópico."),
  questionGoal: z.coerce
    .number({ invalid_type_error: "Informe um número inteiro." })
    .int("A meta deve ser um número inteiro.")
    .min(0, "A meta de questões deve ser maior ou igual a zero."),
});

export const updateTopicFormSchema = createTopicFormSchema.extend({
  displayOrder: z.coerce.number().int().min(0),
  status: topicStatusSchema,
});

export type PlanFormValues = z.infer<typeof planFormSchema>;
export type CreateTopicFormValues = z.infer<typeof createTopicFormSchema>;
export type UpdateTopicFormValues = z.infer<typeof updateTopicFormSchema>;
