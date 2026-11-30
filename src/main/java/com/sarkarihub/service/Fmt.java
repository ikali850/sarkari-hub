package com.sarkarihub.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;

/** Date helpers for templates: ${@fmt.dt(x)}. */
@Component("fmt")
public class Fmt {
    private static final ZoneId ZONE = ZoneId.systemDefault();
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm").withZone(ZONE);
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("dd MMM yyyy").withZone(ZONE);

    public String dt(Instant i) { return i == null ? "-" : DT.format(i); }
    public String d(Instant i) { return i == null ? "-" : D.format(i); }
    public String ld(LocalDate d) { return d == null ? "-" : d.format(DateTimeFormatter.ofPattern("dd MMM yyyy")); }
    public boolean recent(Instant i, int days) { return i != null && i.isAfter(Instant.now().minus(days, ChronoUnit.DAYS)); }
    public long days(LocalDate d) { return d == null ? 0 : ChronoUnit.DAYS.between(LocalDate.now(), d); }
}
