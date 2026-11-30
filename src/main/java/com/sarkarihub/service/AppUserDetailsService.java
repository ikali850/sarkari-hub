package com.sarkarihub.service;

import com.sarkarihub.domain.AppUser;
import com.sarkarihub.repo.AppUserRepository;
import java.time.Instant;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AppUserDetailsService implements UserDetailsService {
    private final AppUserRepository users;

    public AppUserDetailsService(AppUserRepository users) { this.users = users; }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        AppUser u = users.findByEmailIgnoreCase(email).orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
        boolean locked = u.getLockedUntil() != null && u.getLockedUntil().isAfter(Instant.now());
        return User.withUsername(u.getEmail()).password(u.getPasswordHash()).roles(u.getRole().name())
            .disabled(!u.isEnabled()).accountLocked(locked).build();
    }
}
