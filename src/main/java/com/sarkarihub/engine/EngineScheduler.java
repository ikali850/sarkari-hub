package com.sarkarihub.engine;

import com.sarkarihub.config.AppProperties;
import com.sarkarihub.service.TaskService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Runs the engine on a schedule. Cron expressions come from application.yml (app.engine.*). */
@Component
public class EngineScheduler {
    private static final Logger log = LoggerFactory.getLogger(EngineScheduler.class);
    private final AppProperties props;
    private final ScanEngine engine;
    private final TaskService tasks;

    public EngineScheduler(AppProperties props, ScanEngine engine, TaskService tasks) {
        this.props = props; this.engine = engine; this.tasks = tasks;
    }

    @Scheduled(cron = "${app.engine.discover-cron}")
    public void discover() {
        if (!props.getEngine().isEnabled()) return;
        try { log.info("Organization scan: {}", engine.scanAllDue(false)); } catch (Exception e) { log.error("Organization scan failed", e); }
    }

    @Scheduled(cron = "${app.engine.tracker-cron}")
    public void track() {
        if (!props.getEngine().isEnabled()) return;
        try { log.info("Phase tracking: {}", engine.trackAllDue(false)); } catch (Exception e) { log.error("Phase tracking failed", e); }
    }

    @Scheduled(cron = "0 */10 * * * *")
    public void syncTasks() {
        try { tasks.sync(); } catch (Exception e) { log.error("Task sync failed", e); }
    }
}
