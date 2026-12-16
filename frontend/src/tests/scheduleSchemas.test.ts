import { describe, expect, it } from "vitest";
import {
  addDaysIso,
  addYearsClampedIso,
  ALL_DAYS_OF_WEEK_ISO,
  daySlotSchema,
  scheduleFormSchema,
} from "@/lib/validation/scheduleSchemas";

const TOPIC_A = "11111111-1111-1111-1111-111111111111";
const TOPIC_B = "22222222-2222-2222-2222-222222222222";
const PLAN_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";

function buildValidFormPayload() {
  return {
    planId: PLAN_ID,
    name: "Rotina Dezembro",
    startDate: "2026-12-15",
    endDate: "2026-12-31",
    timezone: "America/Sao_Paulo",
    weekDays: ALL_DAYS_OF_WEEK_ISO.map((dayOfWeek) => ({
      dayOfWeek,
      slots:
        dayOfWeek === "MONDAY"
          ? [
              {
                startTime: "19:00",
                endTime: "20:30",
                crossesMidnight: false,
                topicId: TOPIC_A,
              },
            ]
          : [],
    })),
    calendarExceptions: [],
  };
}

describe("scheduleSchemas", () => {
  describe("date helpers & endDate bounds (US1)", () => {
    it("computes +28 days and leap-year-safe +1 year max endDate", () => {
      expect(addDaysIso("2026-12-15", 28)).toBe("2027-01-12");
      expect(addYearsClampedIso("2026-12-15", 1)).toBe("2027-12-15");
      expect(addYearsClampedIso("2024-02-29", 1)).toBe("2025-02-28");
    });

    it("allows endDate equal to startDate and up to 1 year, rejecting < startDate or > 1 year", () => {
      const sameDay = {
        ...buildValidFormPayload(),
        startDate: "2026-12-15",
        endDate: "2026-12-15",
      };
      expect(scheduleFormSchema.safeParse(sameDay).success).toBe(true);

      const oneYear = {
        ...buildValidFormPayload(),
        startDate: "2026-12-15",
        endDate: "2027-12-15",
      };
      expect(scheduleFormSchema.safeParse(oneYear).success).toBe(true);

      const beforeStart = scheduleFormSchema.safeParse({
        ...buildValidFormPayload(),
        startDate: "2026-12-15",
        endDate: "2026-12-14",
      });
      expect(beforeStart.success).toBe(false);
      if (!beforeStart.success) {
        expect(beforeStart.error.issues[0]?.path).toEqual(["endDate"]);
      }

      const overOneYear = scheduleFormSchema.safeParse({
        ...buildValidFormPayload(),
        startDate: "2026-12-15",
        endDate: "2027-12-16",
      });
      expect(overOneYear.success).toBe(false);
      if (!overOneYear.success) {
        expect(overOneYear.error.issues[0]?.path).toEqual(["endDate"]);
      }
    });
  });

  describe("integrated daySlotSchema & same-day overlaps (US2)", () => {
    it("enforces endTime > startTime unless crossesMidnight and rejects endTime === startTime", () => {
      expect(
        daySlotSchema.safeParse({
          startTime: "19:00",
          endTime: "20:30",
          crossesMidnight: false,
          topicId: TOPIC_A,
        }).success
      ).toBe(true);

      expect(
        daySlotSchema.safeParse({
          startTime: "23:00",
          endTime: "00:30",
          crossesMidnight: true,
          topicId: TOPIC_A,
        }).success
      ).toBe(true);

      expect(
        daySlotSchema.safeParse({
          startTime: "20:00",
          endTime: "19:00",
          crossesMidnight: false,
          topicId: TOPIC_A,
        }).success
      ).toBe(false);

      expect(
        daySlotSchema.safeParse({
          startTime: "19:00",
          endTime: "19:00",
          crossesMidnight: false,
          topicId: TOPIC_A,
        }).success
      ).toBe(false);

      expect(
        daySlotSchema.safeParse({
          startTime: "22:00",
          endTime: "22:00",
          crossesMidnight: true,
          topicId: TOPIC_A,
        }).success
      ).toBe(false);

      expect(
        daySlotSchema.safeParse({
          startTime: "19:00",
          endTime: "20:00",
          crossesMidnight: false,
          topicId: "   ",
        }).success
      ).toBe(false);
    });

    it("rejects overlapping slots on the same weekday (including midnight-crossing) and allows adjacent slots", () => {
      const payload = buildValidFormPayload();
      payload.weekDays[0].slots = [
        {
          startTime: "19:00",
          endTime: "20:30",
          crossesMidnight: false,
          topicId: TOPIC_A,
        },
        {
          startTime: "20:00",
          endTime: "21:00",
          crossesMidnight: false,
          topicId: TOPIC_B,
        },
      ];

      const overlapped = scheduleFormSchema.safeParse(payload);
      expect(overlapped.success).toBe(false);
      if (!overlapped.success) {
        expect(overlapped.error.issues[0]?.path).toEqual([
          "weekDays",
          0,
          "slots",
          1,
          "startTime",
        ]);
      }

      // Midnight overlap: 22:00-23:30 vs 23:15-00:30 (+1d)
      payload.weekDays[0].slots = [
        {
          startTime: "22:00",
          endTime: "23:30",
          crossesMidnight: false,
          topicId: TOPIC_A,
        },
        {
          startTime: "23:15",
          endTime: "00:30",
          crossesMidnight: true,
          topicId: TOPIC_B,
        },
      ];
      expect(scheduleFormSchema.safeParse(payload).success).toBe(false);

      // Adjacent boundary (19:00-20:00 and 20:00-21:00) is valid
      payload.weekDays[0].slots = [
        {
          startTime: "19:00",
          endTime: "20:00",
          crossesMidnight: false,
          topicId: TOPIC_A,
        },
        {
          startTime: "20:00",
          endTime: "21:00",
          crossesMidnight: false,
          topicId: TOPIC_B,
        },
      ];
      expect(scheduleFormSchema.safeParse(payload).success).toBe(true);
    });
  });

  describe("7-day weekDays structure & sourceDayOfWeek refinement (US3)", () => {
    it("rejects schedules with 0 slots across the week or > 12 slots on a single day", () => {
      const emptyWeek = buildValidFormPayload();
      emptyWeek.weekDays = ALL_DAYS_OF_WEEK_ISO.map((dayOfWeek) => ({
        dayOfWeek,
        slots: [],
      }));
      const emptyRes = scheduleFormSchema.safeParse(emptyWeek);
      expect(emptyRes.success).toBe(false);

      const overCap = buildValidFormPayload();
      overCap.weekDays[0].slots = Array.from({ length: 13 }, (_, idx) => ({
        startTime: `${String(idx).padStart(2, "0")}:00`,
        endTime: `${String(idx).padStart(2, "0")}:30`,
        crossesMidnight: false,
        topicId: TOPIC_A,
      }));
      expect(scheduleFormSchema.safeParse(overCap).success).toBe(false);
    });

    it("requires sourceDayOfWeek pointing to a populated weekday when an AVAILABLE exception falls on an empty weekday", () => {
      // 2026-12-20 is SUNDAY (empty in buildValidFormPayload, where only MONDAY has slots)
      const missingSource = {
        ...buildValidFormPayload(),
        calendarExceptions: [
          {
            exceptionDate: "2026-12-20",
            exceptionType: "AVAILABLE" as const,
            reason: "Domingo extra",
          },
        ],
      };
      const resMissing = scheduleFormSchema.safeParse(missingSource);
      expect(resMissing.success).toBe(false);
      if (!resMissing.success) {
        expect(resMissing.error.issues[0]?.path).toEqual([
          "calendarExceptions",
          0,
          "sourceDayOfWeek",
        ]);
      }

      // Pointing to TUESDAY (also empty) -> rejected
      const emptySource = {
        ...buildValidFormPayload(),
        calendarExceptions: [
          {
            exceptionDate: "2026-12-20",
            exceptionType: "AVAILABLE" as const,
            reason: "Domingo extra",
            sourceDayOfWeek: "TUESDAY" as const,
          },
        ],
      };
      expect(scheduleFormSchema.safeParse(emptySource).success).toBe(false);

      // Pointing to MONDAY (populated) -> accepted
      const validSource = {
        ...buildValidFormPayload(),
        calendarExceptions: [
          {
            exceptionDate: "2026-12-20",
            exceptionType: "AVAILABLE" as const,
            reason: "Domingo extra",
            sourceDayOfWeek: "MONDAY" as const,
          },
        ],
      };
      expect(scheduleFormSchema.safeParse(validSource).success).toBe(true);
    });
  });
});
