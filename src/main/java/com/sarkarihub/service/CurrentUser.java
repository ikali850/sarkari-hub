package com.sarkarihub.service;

import com.sarkarihub.domain.AppUser;
import com.sarkarihub.repo.AppUserRepository;
import java.security.Principal;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {
    private final AppUserRepository users;

    public CurrentUser(AppUserRepository users) { this.users = users; }

    public AppUser get(Principal p) {
        return users.findByEmailIgnoreCase(p.getName()).orElseThrow(() -> new IllegalStateException("No user"));
    }
}
