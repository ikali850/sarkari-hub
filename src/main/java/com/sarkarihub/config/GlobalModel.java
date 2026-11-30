package com.sarkarihub.config;

import com.sarkarihub.domain.Enums;
import com.sarkarihub.repo.AlertRepository;
import com.sarkarihub.repo.CommentRepository;
import com.sarkarihub.repo.ContactMessageRepository;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Values every page needs (site name, badge counts, categories). */
@ControllerAdvice
public class GlobalModel {
    private final AppProperties props;
    private final AlertRepository alerts;
    private final CommentRepository comments;
    private final ContactMessageRepository messages;

    public GlobalModel(AppProperties props, AlertRepository alerts, CommentRepository comments, ContactMessageRepository messages) {
        this.props = props; this.alerts = alerts; this.comments = comments; this.messages = messages;
    }

    @ModelAttribute("site") public AppProperties.Site site() { return props.getSite(); }
    @ModelAttribute("categories") public Enums.PostCategory[] categories() { return Enums.PostCategory.values(); }
    @ModelAttribute("alertCount") public long alertCount() { return alerts.countByStatus(Enums.AlertStatus.NEW); }
    @ModelAttribute("inboxCount")
    public long inboxCount() {
        return comments.countByStatus(Enums.CommentStatus.PENDING) + messages.countByStatus(Enums.MessageStatus.NEW);
    }
}
