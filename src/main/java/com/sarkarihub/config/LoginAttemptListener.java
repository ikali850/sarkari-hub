package com.sarkarihub.config;

import com.sarkarihub.repo.AppUserRepository;
import java.time.Duration;
import java.time.Instant;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Locks an account for a while after too many wrong passwords. */
@Component
public class LoginAttemptListener {
    private final AppUserRepository users;
    private final AppProperties props;

    public LoginAttemptListener(AppUserRepository users, AppProperties props) { this.users = users; this.props = props; }

    @EventListener @Transactional
    public void onFailure(AuthenticationFailureBadCredentialsEvent e) {
        users.findByEmailIgnoreCase(e.getAuthentication().getName()).ifPresent(u -> {
            u.setFailedAttempts(u.getFailedAttempts() + 1);
            if (u.getFailedAttempts() >= props.getSecurity().getMaxFailedAttempts()) {
                u.setLockedUntil(Instant.now().plus(Duration.ofMinutes(props.getSecurity().getLockMinutes())));
                u.setFailedAttempts(0);
            }
            users.save(u);
        });
    }

    @EventListener @Transactional
    public void onSuccess(AuthenticationSuccessEvent e) {
        users.findByEmailIgnoreCase(e.getAuthentication().getName()).ifPresent(u -> {
            u.setFailedAttempts(0);
            u.setLockedUntil(null);
            users.save(u);
        });
    }
}
