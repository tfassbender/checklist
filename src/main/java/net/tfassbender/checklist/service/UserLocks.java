package net.tfassbender.checklist.service;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * One lock per user for every "load file, change it, save it" sequence. Without it, two parallel requests
 * (e.g. checking two items quickly) load the same state and the second save drops the first change.
 */
@ApplicationScoped
public class UserLocks {

    private final Map<String, Object> locks = new ConcurrentHashMap<>();

    public <T> T withLock(String username, Supplier<T> action) {
        Object lock = locks.computeIfAbsent(username.toLowerCase(Locale.ROOT), key -> new Object());
        synchronized (lock) {
            return action.get();
        }
    }
}
