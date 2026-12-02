package io.github.lynceus.ingestion.service;

import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

@Service
public class GithubCacheService {

    private static final long TTL_SECONDS = 60;
    private static final int MAX_ENTRIES = 100;
    private static final int MAX_BODY_BYTES = 512 * 1024;

    private record Entry(String body, int status, Instant expiresAt) {}

    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    // Insertion-order (accessOrder=false): get() does not reorder the map,
    // so concurrent reads can safely share the read lock.
    private final Map<String, Entry> cache = new LinkedHashMap<>(MAX_ENTRIES, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
            return size() > MAX_ENTRIES;
        }
    };

    public record CachedResponse(String body, int status) {}

    public CachedResponse get(String key) {
        lock.readLock().lock();
        try {
            Entry entry = cache.get(key);
            if (entry == null) return null;
            if (!Instant.now().isAfter(entry.expiresAt())) {
                return new CachedResponse(entry.body(), entry.status());
            }
        } finally {
            lock.readLock().unlock();
        }
        // Entry is expired — remove it under write lock (double-checked pattern)
        lock.writeLock().lock();
        try {
            Entry entry = cache.get(key);
            if (entry != null && Instant.now().isAfter(entry.expiresAt())) {
                cache.remove(key);
            }
        } finally {
            lock.writeLock().unlock();
        }
        return null;
    }

    public void put(String key, String body, int status) {
        if (body != null && body.length() > MAX_BODY_BYTES) return;
        lock.writeLock().lock();
        try {
            cache.put(key, new Entry(body, status, Instant.now().plusSeconds(TTL_SECONDS)));
        } finally {
            lock.writeLock().unlock();
        }
    }
}
