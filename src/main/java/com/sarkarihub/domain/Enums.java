package com.sarkarihub.domain;

/** All enumerations in one place. */
public final class Enums {
    private Enums() {}

    public enum Role { ADMIN, EDITOR }
    public enum RecruitmentStatus { DRAFT, ACTIVE, COMPLETED, ARCHIVED }
    public enum PhaseStatus { NOT_STARTED, IN_PROGRESS, COMPLETED, POSTPONED, CANCELLED, NOT_REQUIRED }
    public enum TrackMode { AUTO, MANUAL }
    public enum ScanFrequency { DAILY, WEEKLY }
    public enum SourceType { NOTICE, RECRUITMENT, RESULT, ADMIT_CARD, OTHER }
    public enum AlertKind { NEW_NOTICE, UPDATE, DOCUMENT_REVISED, PHASE_FOUND, SOURCE_FAILED }
    public enum AlertStatus { NEW, ACCEPTED, IGNORED }
    public enum TaskStatus { TODO, IN_PROGRESS, DONE }
    public enum Priority { CRITICAL, HIGH, MEDIUM, LOW }
    public enum CommentStatus { PENDING, APPROVED, SPAM }
    public enum MessageStatus { NEW, READ, CLOSED }
    /** Phase state used on screens (timeline). */
    public enum PhaseState { DONE, RUNNING, AWAITED, WAITING }

    public enum PostCategory {
        LATEST_JOBS("Latest Jobs", "latest-jobs"), ADMIT_CARD("Admit Card", "admit-card"), EXAM("Exam", "exam"),
        RESULT("Result", "result"), ANSWER_KEY("Answer Key", "answer-key"), ADMISSION("Admission", "admission"),
        SYLLABUS("Syllabus", "syllabus");
        private final String label;
        private final String slug;
        PostCategory(String label, String slug) { this.label = label; this.slug = slug; }
        public String getLabel() { return label; }
        public String getSlug() { return slug; }
        public static PostCategory bySlug(String s) {
            for (PostCategory c : values()) if (c.slug.equals(s)) return c;
            return null;
        }
    }
}
