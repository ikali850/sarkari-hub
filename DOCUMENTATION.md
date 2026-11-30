# SarkariHub Documentation

## 1. What the application does

You publish government recruitments and follow each one from **notification to final result** (document verification and medical are not tracked). The application helps in three ways:

1. **Finds new recruitments** by scanning the URLs of each organization on a schedule.
2. **Tracks open recruitments** by watching only the phase that is waiting for an official release.
3. **Tells the right person what to do next**, with a task, a calendar entry and a queue, and falls back to manual checking when the engine finds nothing.

The engine never publishes anything. It raises **alerts**. A person accepts or ignores them.

## 2. Main concepts

| Concept | Meaning |
|---|---|
| Organization | Who announces recruitments (UPPRPB, SSC...). Has importance 1 to 5, scan frequency (daily or weekly), monitoring on or off, and several scan URLs. |
| Organization source | One URL of an organization (notice page, recruitment page, results page). Has a CSS selector and an adapter type. |
| Recruitment | One announcement. Status: Draft, Active, Completed, Archived. Has official sources, phases and sections. |
| Phase | One step, for example Application, Admit Card, Exam, Result, Final Result. |
| Post group | When one notification covers several posts (Constable, Sub Inspector), each post has its own phases. Phases with an empty group apply to all posts. |
| Alert | Something the engine found that needs a decision. |
| Notice archive | Memory of every notice already handled. Nothing in it is alerted again. |
| Task | Work for a person. Tracking tasks are created and closed automatically. |

### Phase types

- **Date based** (Application, Exam, Physical Test): ends on its expected date, or when you mark it completed. Not monitored.
- **Awaited release** (Admit Card, Result, Final Result): ends only when it is released. This is what the engine looks for.

Each phase has a mode: **Auto** (engine checks its sources) or **Manual** (an editor checks).

## 3. The tracking rule (the core idea)

For every post group, take its phases in order and find the first one that has not ended.

- If that phase is date based: it is running. Nothing is monitored.
- If it is an awaited release: **this is the tracked phase.** It enters the Tracking queue, a task is created for the editor, and (if Auto) the engine checks for it.

So a new post whose Application is running is not monitored. When the application date passes, the Admit Card becomes tracked. After the exam date passes, the Result is tracked, and so on. With 200 recruitments you only see what is waiting for something.

**Priority** orders the queue: recruitment score (vacancies 30, organization importance 25, nearest date 25, reader views 20) times 0.6, plus date closeness times 0.4. An admin can override the priority on a recruitment.

**Finished:** when every phase of every group has ended, the dashboard shows "Final result is out". An admin or editor presses **Complete and archive** (or **Complete, keep visible**). Tracking and its tasks stop. Reopen is possible.

## 4. Engine module A: organization scanner (new notices)

Runs from `EngineScheduler` (`app.engine.discover-cron`, every hour by default). Each run checks which organizations are **due** (daily: 23 hours since the last scan, weekly: about 7 days) and scans only those. "Scan now" buttons on the Engine page force a scan.

For each enabled source URL:

1. Read the page with the adapter and CSS selector of that source (`PageFetcher` handles robots.txt, delay, retries, timeouts, redirects).
2. Compute a hash of the list of links. If unchanged since the last scan, stop (logged as "No change").
3. For each link:
   - Already handled (its URL fingerprint or its title fingerprint is in the Notice archive)? Skip. If it is a known PDF, re-read it and raise **Document revised** if its content hash changed.
   - New PDF: read the first pages with PDFBox to find the advertisement number.
   - Classify with the keyword lists (`recruitment-keywords`, `noise-keywords`, `update-keywords`) and a confidence score.
   - **Match to an existing recruitment** by advertisement number, or by title similarity (80 percent) within the same organization.
     - Matched and the text looks like an update (extended, revised, corrigendum): alert **Update**.
     - Matched otherwise: remembered as "already covered".
   - Not matched and not a recruitment: remembered as automatic noise (restorable).
   - Not matched and a recruitment: alert **New notice**.
   - Every outcome is written to the Notice archive, so nothing repeats.
4. A source that fails (error, or zero links found) raises one **Source failed** alert until you acknowledge it.

What you do with an alert: **Create recruitment** (a draft with default phases, assigned to you, plus a task), **Add to existing** (creates a verification task), or **Ignore and remember** (with a reason).

## 5. Engine module B: phase tracker (open recruitments)

Runs from `EngineScheduler` (`app.engine.tracker-cron`, every 2 hours by default) for tracked phases in **Auto** mode. High or critical priority phases, or phases whose date is within 7 days, are checked every `hot-interval-hours`; others every `cold-interval-hours`.

For a phase it reads, in order: the phase source URL, the recruitment's official sources, and the organization's notice, admit card and result URLs. It looks for links whose text contains the phase keywords (admit card, hall ticket, result, merit list, and so on; "Pre" and "Main" phases require that word) and that belong to this recruitment (advertisement number, or most of its title words; PDFs are read when the title alone is not enough).

- **Found:** alert **Phase found**. Accepting it marks the phase released (today's date) and the next phase becomes tracked.
- **Not found:** the check is recorded on the phase and in the scan log. When the expected date has passed, the phase shows as **overdue**, and a **manual check task** is created.
- **No source at all:** a manual task asks someone to add a source or check by hand.
- Findings are remembered, so the same detail is not shown twice.

## 6. When the engine finds nothing

Open **Tracking queue**. Overdue rows need a person. Check the official source, then:

- **Mark released**: the phase is completed today, and the next phase is tracked.
- **Change date**: records the old and new date and the reason (for example "extended").
- **Checked today, not out**: records the manual check so you can see who looked and when.

Every manual action is logged. Changing a phase date is also shown to visitors under "Latest updates".

## 7. Calendar, dashboard, public site

- **Calendar** (`/admin/calendar`): month grid with phase starts, ends, expected releases, completed phases and due tasks. The **Today** panel (also on the dashboard) lists what starts, ends or is expected today, the next 7 days, and what is overdue.
- **Dashboard**: counts, ready-to-complete recruitments, the tracking queue, new alerts, your tasks.
- **Organization page** (`/admin/orgs/{id}`): the scan URLs with their last status, and every recruitment of that organization with its current phase.
- **Public site**: posts are grouped by their **current phase** (Latest Jobs, Admit Card, Exam, Result...) unless you pick a category manually. Each post page shows the **progress timeline** per post group, the current status, the written sections, latest updates, official sources and comments. **Trending top 10**: positions you pin on a recruitment come first, the rest fill by page views. On phones a bottom navigation bar replaces the category tabs. Organization pages list all recruitments of an organization.

## 8. Extending or replacing the engine

- **Better reading of a site:** implement `SourceAdapter` (`type()`, `fetch(url, selector)`) as a Spring `@Component`. It appears in the adapter list on the organization source form. Use it for RSS or JSON APIs, a parser written for one site, or a headless browser for pages that need JavaScript. Return `FoundItem` records (title, URL, date text, is PDF).
- **Per site tuning without code:** change the CSS selector on the source (for example `table.notices a[href]`).
- **Smarter classification:** edit the keyword lists in `application.yml`, or replace `NoticeClassifier`.
- **Replace the engine:** provide a `ScanEngine` bean annotated `@Primary` (`scanOrganization`, `scanAllDue`, `trackPhase`, `trackAllDue`). The scheduler and the admin buttons will use it.
- **Run it elsewhere:** the engine only talks to the database through repositories, so it can be split into its own service later.
- The scan log (`ScanLog`) and the Notice archive (`SeenItem`) are the places to watch while you tune it.

## 9. Configuration reference (`application.yml`)

| Key | Default | Meaning |
|---|---|---|
| `app.site.name`, `tagline`, `contact-email`, `footer` | | Texts on the public site |
| `app.admin.email`, `app.admin.password` | env `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD` | First admin, created only on an empty database |
| `app.seed-demo` | true in dev | Create demo data on an empty database |
| `app.ui.per-page`, `home-box-size`, `trending-size` | 12, 8, 10 | List sizes |
| `app.security.max-failed-attempts`, `lock-minutes` | 5, 15 | Account lockout |
| `app.security.rate-limit-per-minute` | 10 | POSTs per IP per minute on public forms and login |
| `app.engine.enabled` | true | Master switch for scheduled scans |
| `app.engine.user-agent` | | Identify your bot. Put a contact URL in it. |
| `app.engine.timeout-ms`, `retries`, `request-delay-ms` | 15000, 2, 1500 | Politeness and resilience |
| `app.engine.respect-robots` | true | Obey robots.txt |
| `app.engine.max-items-per-page` | 200 | Links read per page |
| `app.engine.discover-cron` | `0 5 * * * *` | When to check which organizations are due |
| `app.engine.tracker-cron` | `0 20 */2 * * *` | When to check tracked phases |
| `app.engine.hot-interval-hours`, `cold-interval-hours` | 3, 24 | How often a phase is rechecked |
| `app.engine.noise-threshold` | 40 | Confidence below which a notice counts as not a recruitment |
| `app.engine.pdf-deep-scan`, `pdf-max-pages`, `max-pdf-per-run` | true, 2, 15 | Reading PDFs |
| `app.engine.recruitment-keywords`, `noise-keywords`, `update-keywords` | lists | Classification |
| `server.servlet.session.timeout` | 30m | Admin session length |

## 10. Roles and security

| | Admin | Editor |
|---|---|---|
| Recruitments, phases, sections, sources | yes | yes |
| Tracking queue actions, tasks, inbox, alerts | yes | yes |
| Publish, hide, delete recruitments | yes | no |
| Organizations and their URLs (create, edit, delete) | yes | view only |
| Engine controls, scan log | yes | no |
| Users | yes | no |

Security measures: BCrypt (cost 12) passwords with a strength rule; account lockout; CSRF protection on every POST; session rotation on login, HttpOnly and SameSite cookies, Secure in production; method and URL level role checks; ownership checks on phase, section and source IDs; Bean Validation on every form and restricted field binding (no mass assignment); rich text sanitized with a Jsoup allow list before saving and rendered only after sanitizing; Content Security Policy without inline scripts, frame denial, referrer policy; per IP rate limit on public forms and login; honeypot fields on comment and contact forms; and **SSRF protection** in the engine (only public http and https addresses, checked again on every redirect, so a URL cannot point the server at an internal address).

## 11. Data model

`app_user`, `organization`, `organization_source`, `recruitment`, `recruitment_source`, `phase`, `phase_date_change`, `section`, `task`, `alert`, `seen_item` (the Notice archive), `scan_log`, `comment`, `contact_message`.
Key relations: an organization has many sources and recruitments; a recruitment has many phases, sections and sources; tasks and alerts may point to a recruitment and a phase. `seen_item.fingerprint` is unique and is what prevents repeated alerts.

## 12. Operating notes

- One instance should run the scheduler. If you run several servers, set `app.engine.enabled=false` on the others, or add a database lock.
- The scanner is polite on purpose. Keep the delay, use official pages only, and respect each site's terms.
- Back up the database. `seen_item` is valuable: without it, old notices would alert again.
- The built-in rate limiter is per process. Use your gateway for stronger limits.
- Images and file uploads are not part of this version.

## 13. Known limits

- The code was written without compiling in the authoring environment. Expect to fix small compile errors on first build.
- Generic HTML reading depends on how each website is built. Tune the selector per site, or add an adapter.
- Scanned PDFs (images) return no text. OCR can be added inside `PdfTextExtractor`.
- Email notifications are not included. Admin notification is in the dashboard, alerts, tasks, calendar and the sidebar badges.
