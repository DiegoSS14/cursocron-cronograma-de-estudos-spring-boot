package com.cursocron.domain.schedule;

import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.DaySlot;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Generates the deterministic chronological sequence of available calendar slots
 * for a given {@link CyclicSchedule} over an inclusive date range, strictly
 * clamped within {@code [schedule.startDate(), schedule.endDate()]}.
 */
public final class AvailableSlotTimeline {

    public record SlotOccurrence(
            LocalDate scheduledDate,
            int slotIndex,
            OffsetDateTime plannedStartAt,
            OffsetDateTime plannedEndAt,
            DaySlot daySlot
    ) {}

    private AvailableSlotTimeline() {
    }

    public static List<SlotOccurrence> generate(
            CyclicSchedule schedule,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        return generate(schedule, fromDate, toDate, true);
    }

    public static List<SlotOccurrence> generateUnclamped(
            CyclicSchedule schedule,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        return generate(schedule, fromDate, toDate, false);
    }

    private static List<SlotOccurrence> generate(
            CyclicSchedule schedule,
            LocalDate fromDate,
            LocalDate toDate,
            boolean clampToEndDate
    ) {
        Objects.requireNonNull(schedule, "schedule must not be null");
        Objects.requireNonNull(fromDate, "fromDate must not be null");
        Objects.requireNonNull(toDate, "toDate must not be null");

        if (toDate.isBefore(fromDate)) {
            return List.of();
        }

        LocalDate effectiveStart = fromDate.isBefore(schedule.startDate())
                ? schedule.startDate()
                : fromDate;
        LocalDate effectiveEnd = (clampToEndDate && toDate.isAfter(schedule.endDate()))
                ? schedule.endDate()
                : toDate;

        if (effectiveEnd.isBefore(effectiveStart)) {
            return List.of();
        }

        ZoneId zoneId = schedule.timezone();
        List<SlotOccurrence> occurrences = new ArrayList<>();

        for (LocalDate current = effectiveStart; !current.isAfter(effectiveEnd); current = current.plusDays(1)) {
            List<DaySlot> daySlots = clampToEndDate
                    ? schedule.slotsFor(current)
                    : schedule.slotsForUnclamped(current);
            if (daySlots.isEmpty()) {
                continue;
            }
            for (DaySlot slot : daySlots) {
                ZonedDateTime startZdt = ZonedDateTime.of(current, slot.startTime(), zoneId);
                LocalDate slotEndDate = slot.crossesMidnight() ? current.plusDays(1) : current;
                ZonedDateTime endZdt = ZonedDateTime.of(slotEndDate, slot.endTime(), zoneId);

                OffsetDateTime plannedStartAt = startZdt.toOffsetDateTime();
                OffsetDateTime plannedEndAt = endZdt.toOffsetDateTime();

                if (!plannedEndAt.isAfter(plannedStartAt)) {
                    plannedEndAt = plannedStartAt.plusMinutes(1);
                }

                occurrences.add(new SlotOccurrence(
                        current,
                        slot.position(),
                        plannedStartAt,
                        plannedEndAt,
                        slot
                ));
            }
        }

        return List.copyOf(occurrences);
    }
}
