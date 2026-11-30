package com.sarkarihub.config;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** All application settings. Edit them in application.yml (or with environment variables). */
@Getter @Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private Site site = new Site();
    private Admin admin = new Admin();
    private Engine engine = new Engine();
    private Security security = new Security();
    private Ui ui = new Ui();
    private boolean seedDemo = false;

    @Getter @Setter public static class Site {
        private String name = "SarkariHub";
        private String tagline = "Latest government jobs, admit cards and results in one place";
        private String contactEmail = "contact@example.com";
        private String footer = "Independent job information portal. Always verify details on the official website.";
    }
    @Getter @Setter public static class Admin {
        private String email = "admin@example.com";
        private String name = "Administrator";
        private String password = "";
    }
    @Getter @Setter public static class Engine {
        private boolean enabled = true;
        private String userAgent = "SarkariHubBot/1.0";
        private int timeoutMs = 15000;
        private int retries = 2;
        private int requestDelayMs = 1500;
        private int maxItemsPerPage = 200;
        private boolean respectRobots = true;
        private String discoverCron = "0 5 * * * *";
        private String trackerCron = "0 20 */2 * * *";
        private int hotIntervalHours = 3;
        private int coldIntervalHours = 24;
        private int noiseThreshold = 40;
        private boolean pdfDeepScan = true;
        private int pdfMaxPages = 2;
        private int maxPdfPerRun = 15;
        private List<String> recruitmentKeywords = new ArrayList<>();
        private List<String> noiseKeywords = new ArrayList<>();
        private List<String> updateKeywords = new ArrayList<>();
    }
    @Getter @Setter public static class Security {
        private int maxFailedAttempts = 5;
        private int lockMinutes = 15;
        private int rateLimitPerMinute = 10;
    }
    @Getter @Setter public static class Ui {
        private int perPage = 12;
        private int homeBoxSize = 8;
        private int trendingSize = 10;
    }
}
