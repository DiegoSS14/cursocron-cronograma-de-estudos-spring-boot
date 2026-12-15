package com.cursocron.domain.schedule;

import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.ScheduleSlotWindow;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Generates the deterministic chronological sequence of available calendar slots
 * for a given {@link CyclicSchedule} over an inclusive date range.
 */
public final class AvailableSlotTimeline {

    public record SlotOccurrence(
            LocalDate scheduledDate,
            int slotIndex,
            OffsetDateTime plannedStartAt,
            OffsetDateTime plannedEndAt
    ) {}

    private AvailableSlotTimeline() {
    }

    public static List<SlotOccurrence> generate(
            CyclicSchedule schedule,
            LocalDate fromDate,
            LocalDate toDate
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

        if (toDate.isBefore(effectiveStart)) {
            return List.of();
        }

        List<ScheduleSlotWindow> orderedWindows = schedule.slotWindows().stream()
                .sorted(Comparator.comparingInt(ScheduleSlotWindow::slotIndex))
                .toList();

        ZoneId zoneId = schedule.timezone();
        List<SlotOccurrence> occurrences = new ArrayList<>();

        for (LocalDate current = effectiveStart; !current.isAfter(toDate); current = current.plusDays(1)) {
            if (!schedule.isDateAvailable(current)) {
                continue;
            }
            for (ScheduleSlotWindow window : orderedWindows) {
                ZonedDateTime startZdt = ZonedDateTime.of(current, window.startTime(), zoneId);
                LocalDate endDate = window.crossesMidnight() ? current.plusDays(1) : current;
                ZonedDateTime endZdt = ZonedDateTime.of(endDate, window.endTime(), zoneId);

                OffsetDateTime plannedStartAt = startZdt.toOffsetDateTime();
                OffsetDateTime plannedEndAt = endZdt.toOffsetDateTime();

                if (!plannedEndAt.isAfter(plannedStartAt)) {
                    plannedEndAt = plannedStartAt.plusMinutes(1);
                }

                occurrences.add(new SlotOccurrence(
                        current,
                        window.slotIndex(),
                        plannedStartAt,
                        plannedEndAt
                ));
            }
        }

        return List.copyOf(occurrences);
    }
}

