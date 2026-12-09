package ru.janeforjane.timeline.security;

import org.springframework.stereotype.Component;

@Component
public class UserContext {

    private final ThreadLocal<Long> currentUserId = new ThreadLocal<>();

    public void set(Long userId) {
        currentUserId.set(userId);
    }

    public Long get() {
        return currentUserId.get();
    }

    public void clear() {
        currentUserId.remove();
    }
}
