package com.example.docket_medaf.timeline;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import com.example.docket_medaf.Dto.PlannedTIME.PlannedTimelineDto;
import com.example.docket_medaf.Dto.PlannedTIME.TimelineItemDto;
import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Util.BusinessDayCalculator;

public class TimelinePlanner {
    private static final String[] STATUS_SEQUENCE = {
            "Shipped",
            "Arrived to final destination",
            "Transfer To WH",
            "Cleared",
            "Delivered"
    };

    private TimelinePlanner() {
    }

    public static PlannedTimelineDto generateFromLtaDate(Docket docket, LocalDateTime ltaDate) {
        if (docket == null) {
            throw new IllegalArgumentException("Docket ne peut pas être null");
        }
        if (ltaDate == null) {
            throw new IllegalArgumentException("Date LTA ne peut pas être null");
        }

        List<TimelineItemDto> items = new ArrayList<>();

        // 1) SHIPPED = Date LTA (قبول الأحد كما هو) + ساعة عمل عشوائية
        ZonedDateTime ltaInCasa = BusinessDayCalculator.toCasablancaZone(ltaDate);
        ZonedDateTime shippedBase = (ltaInCasa.getDayOfWeek() == DayOfWeek.SUNDAY)
                ? ltaInCasa
                : BusinessDayCalculator.skipToNextBusinessDay(ltaInCasa);

        ZonedDateTime shippedAt = addRandomWorkingHour(shippedBase);
        items.add(new TimelineItemDto(STATUS_SEQUENCE[0], shippedAt, true, "USER_INPUT"));

        // 2) ARRIVED = +5 إلى 9 أيام عمل بعد SHIPPED
        int transitDays = ThreadLocalRandom.current().nextInt(5, 10); // 5..9
        ZonedDateTime arrivedAt = BusinessDayCalculator.addBusinessDays(shippedAt, transitDays);
        arrivedAt = BusinessDayCalculator.skipToNextBusinessDay(arrivedAt);
        if (arrivedAt.getDayOfWeek() == DayOfWeek.SUNDAY) {
            arrivedAt = arrivedAt.plusDays(1);
        }
        arrivedAt = addRandomWorkingHour(arrivedAt);
        items.add(new TimelineItemDto(STATUS_SEQUENCE[1], arrivedAt, true, "AUTO_TRANSIT"));

        // 3) TRANSFER TO WH = Arrived + 1 يوم عمل
        ZonedDateTime transferAt = BusinessDayCalculator.addBusinessDays(arrivedAt, 1);
        if (transferAt.getDayOfWeek() == DayOfWeek.SUNDAY) {
            transferAt = transferAt.plusDays(1);
        }
        transferAt = addRandomWorkingHour(transferAt);
        items.add(new TimelineItemDto(STATUS_SEQUENCE[2], transferAt, true, "AUTO_TRANSFER"));

        // 4) CLEARED = Arrived + مهلة حسب اليوم (الجمعة = 2 أيام عمل، غير ذلك = 1)
        int clearanceDays = (arrivedAt.getDayOfWeek() == DayOfWeek.FRIDAY) ? 2 : 1;
        ZonedDateTime clearedAt = BusinessDayCalculator.addBusinessDays(arrivedAt, clearanceDays);
        clearedAt = addRandomWorkingHour(clearedAt);
        items.add(new TimelineItemDto(STATUS_SEQUENCE[3], clearedAt, true, "AUTO_CLEARANCE"));

        // 5) DELIVERED = Cleared + 3–12 ساعات عشوائية (24/24 بلا قيود أوقات العمل)
        ZonedDateTime deliveredAt = addRandomDeliveryHoursAnytime(clearedAt);
        items.add(new TimelineItemDto(STATUS_SEQUENCE[4], deliveredAt, true, "AUTO_DELIVERY"));

        return new PlannedTimelineDto(docket.getId(), docket.getDocketNumber(), items);
    }

    /** يضيف ساعة عمل عشوائية (8h–18h) + دقائق عشوائية */
    private static ZonedDateTime addRandomWorkingHour(ZonedDateTime base) {
        int randomHour = ThreadLocalRandom.current().nextInt(8, 18); // 8..17
        int randomMinute = ThreadLocalRandom.current().nextInt(0, 60);
        return base.withHour(randomHour).withMinute(randomMinute).withSecond(0);
    }

    /**
     * يضيف 3 إلى 12 ساعة عشوائية للتسليم،
     * بلا أي تقييد لأوقات العمل (يقدر يطيح فأي ساعة فـ24/24).
     */
    private static ZonedDateTime addRandomDeliveryHoursAnytime(ZonedDateTime clearedAt) {
        int randomHours = ThreadLocalRandom.current().nextInt(3, 13); // 3..12
        ZonedDateTime deliveryTime = clearedAt.plusHours(randomHours);

        // دقائق عشوائية
        int randomMinute = ThreadLocalRandom.current().nextInt(0, 60);
        deliveryTime = deliveryTime.withMinute(randomMinute).withSecond(0);

        return deliveryTime;
    }
}
