package com.sarkarihub.config;

import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import com.sarkarihub.service.RecruitmentService;
import java.time.LocalDate;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first admin on an empty database and, in the dev profile, some demo data. */
@Component
public class DataInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private final AppUserRepository users;
    private final OrganizationRepository orgs;
    private final RecruitmentRepository recs;
    private final CommentRepository comments;
    private final ContactMessageRepository messages;
    private final RecruitmentService svc;
    private final PasswordEncoder encoder;
    private final AppProperties props;

    public DataInitializer(AppUserRepository users, OrganizationRepository orgs, RecruitmentRepository recs, CommentRepository comments,
                           ContactMessageRepository messages, RecruitmentService svc, PasswordEncoder encoder, AppProperties props) {
        this.users = users; this.orgs = orgs; this.recs = recs; this.comments = comments; this.messages = messages;
        this.svc = svc; this.encoder = encoder; this.props = props;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() == 0) {
            String pw = props.getAdmin().getPassword();
            if (pw == null || pw.isBlank()) {
                pw = UUID.randomUUID().toString().replace("-", "").substring(0, 14) + "A1";
                log.warn("No APP_ADMIN_PASSWORD set. Generated admin password (shown once): {}", pw);
            }
            AppUser a = new AppUser();
            a.setEmail(props.getAdmin().getEmail().toLowerCase()); a.setName(props.getAdmin().getName());
            a.setRole(Enums.Role.ADMIN); a.setPasswordHash(encoder.encode(pw));
            users.save(a);
            log.info("Created admin user {}", a.getEmail());
        }
        if (props.isSeedDemo() && orgs.count() == 0) seedDemo();
    }

    private Organization org(String name, String shortName, String state, String site, int importance) {
        Organization o = new Organization();
        o.setName(name); o.setShortName(shortName); o.setSlug(shortName.toLowerCase()); o.setType("Government"); o.setState(state);
        o.setWebsite("https://" + site); o.setImportance(importance);
        o.setMonitoringEnabled(false);   // demo organizations are not scanned until you turn monitoring on
        OrganizationSource s = new OrganizationSource();
        s.setOrganization(o); s.setLabel("Notices"); s.setUrl("https://" + site + "/notices"); s.setType(Enums.SourceType.NOTICE);
        o.getSources().add(s);
        return orgs.save(o);
    }

    private void seedDemo() {
        AppUser ed = new AppUser();
        ed.setEmail("editor@example.com"); ed.setName("Demo Editor"); ed.setRole(Enums.Role.EDITOR); ed.setPasswordHash(encoder.encode("Editor@12345"));
        users.save(ed);
        Organization up = org("Uttar Pradesh Police Recruitment and Promotion Board", "UPPRPB", "Uttar Pradesh", "uppbpb.gov.in", 5);
        Organization ssc = org("Staff Selection Commission", "SSC", "India", "ssc.gov.in", 5);
        Organization sss = org("UP Subordinate Services Selection Commission", "UPSSSC", "Uttar Pradesh", "upsssc.gov.in", 4);
        Organization rrb = org("Railway Recruitment Boards", "RRB", "India", "rrbcdg.gov.in", 5);
        demo("UP Police Constable Recruitment 2026", up, 32679, 1, 12400, ed);
        demo("SSC CGL 2026", ssc, 14582, 3, 9800, ed);
        demo("UPSSSC PET 2026", sss, 0, 4, 7300, ed);
        demo("UP Police SI Recruitment 2026", up, 4543, 5, 6100, ed);
        demo("SSC GD Constable 2026", ssc, 39481, 5, 8800, ed);
        demo("RRB Group D 2026", rrb, 32438, 3, 11200, ed);
        demo("RRB NTPC Graduate 2026", rrb, 8113, 1, 5400, ed);
        demo("SSC MTS 2026", ssc, 8326, 1, 4300, ed);
        Recruitment first = recs.findAll().get(0);
        Comment c = new Comment();
        c.setRecruitment(first); c.setName("Rahul"); c.setText("Is the last date extended for all posts?");
        comments.save(c);
        ContactMessage cm = new ContactMessage();
        cm.setName("Neha Singh"); cm.setEmail("neha@example.com"); cm.setSubject("Advertising"); cm.setMessage("We would like to advertise on your site.");
        messages.save(cm);
        log.info("Demo data created. Editor login: editor@example.com / Editor@12345");
    }

    /** completed = how many phases of the standard flow are already done (1 = application running, 3 = admit card out, 5 = result out). */
    private void demo(String title, Organization o, int vac, int completed, long hits, AppUser editor) {
        Recruitment f = new Recruitment();
        f.setTitle(title); f.setYear(2026); f.setVacancies(vac); f.setSummary(title + " announced. Read the key details and follow the progress timeline.");
        Recruitment r = svc.create(f, o.getId(), editor.getId(), "std");
        LocalDate today = LocalDate.now();
        int i = 0;
        for (Phase p : r.getPhases()) {
            if (i < completed) { p.setStatus(Enums.PhaseStatus.COMPLETED); p.setActualDate(today.minusDays((long) (completed - i) * 9)); p.setExpectedDate(p.getActualDate()); }
            else { p.setStatus(i == 1 ? Enums.PhaseStatus.IN_PROGRESS : Enums.PhaseStatus.NOT_STARTED); p.setExpectedDate(today.plusDays((long) (i - completed) * 12 + (i == completed ? 3 : 0))); }
            i++;
        }
        RecruitmentSource s = new RecruitmentSource();
        s.setLabel("Official notification"); s.setUrl("https://" + o.getShortName().toLowerCase() + ".gov.in/notices");
        svc.addSource(r, s);
        Section sec = new Section();
        sec.setHeading("Overview"); sec.setBodyHtml("<p>" + title + " has been announced by " + o.getName() + ".</p><ul><li>Apply online on the official website</li><li>Keep your documents ready</li></ul>");
        svc.saveSection(r, null, sec);
        Section fee = new Section();
        fee.setHeading("Application fee"); fee.setBodyHtml("<table><tr><th>Category</th><th>Fee</th></tr><tr><td>General / OBC</td><td>Rs 100</td></tr><tr><td>SC / ST / Female</td><td>Rs 0</td></tr></table>");
        svc.saveSection(r, null, fee);
        r.setHits(hits);
        if (title.startsWith("UP Police Constable")) r.setTrendingRank(1);
        recs.save(r);
        svc.publish(r, true);
    }
}
