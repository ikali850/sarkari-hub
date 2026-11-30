package com.sarkarihub.service;

import com.sarkarihub.domain.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;

/** Priority score 0..100: vacancies 30, organization importance 25, deadline closeness 25, reader interest 20. */
@Service
public class PriorityService {

    public int score(Recruitment r) {
        LocalDate today = LocalDate.now();
        double v = Math.min(1, r.getVacancies() / 20000.0) * 30;
        double o = r.getOrganization().getImportance() / 5.0 * 25;
        long best = Long.MAX_VALUE;
        for (Phase p : r.getPhases()) {
            if (p.getExpectedDate() == null || TrackingService.ended(p, today)) continue;
            long d = ChronoUnit.DAYS.between(today, p.getExpectedDate());
            if (d >= 0 && d <= 30) best = Math.min(best, d);
        }
        double dl = best == Long.MAX_VALUE ? 0 : (1 - best / 30.0) * 25;
        double h = Math.min(1, r.getHits() / 10000.0) * 20;
        return (int) Math.round(v + o + dl + h);
    }

    public Enums.Priority level(Recruitment r) {
        if (r.getPriorityOverride() != null) return r.getPriorityOverride();
        return level(score(r));
    }

    public static Enums.Priority level(int s) {
        return s >= 70 ? Enums.Priority.CRITICAL : s >= 50 ? Enums.Priority.HIGH : s >= 30 ? Enums.Priority.MEDIUM : Enums.Priority.LOW;
    }
}
