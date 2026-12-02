package io.github.lynceus.ingestion.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class GithubCacheServiceTest {

    private GithubCacheService svc;

    @BeforeEach
    void setUp() {
        svc = new GithubCacheService();
    }

    @Test
    void get_missingKey_returnsNull() {
        assertThat(svc.get("missing")).isNull();
    }

    @Test
    void put_and_get_returnsValue() {
        svc.put("key1", "{\"data\":1}", 200);
        GithubCacheService.CachedResponse resp = svc.get("key1");
        assertThat(resp).isNotNull();
        assertThat(resp.body()).isEqualTo("{\"data\":1}");
        assertThat(resp.status()).isEqualTo(200);
    }

    @Test
    void put_oversizedBody_isIgnored() {
        String huge = "x".repeat(512 * 1024 + 1);
        svc.put("bigkey", huge, 200);
        assertThat(svc.get("bigkey")).isNull();
    }

    @Test
    void put_exactlyAtLimit_isStored() {
        String atLimit = "x".repeat(512 * 1024);
        svc.put("limitkey", atLimit, 200);
        assertThat(svc.get("limitkey")).isNotNull();
    }

    @Test
    void put_nullBody_isStored() {
        svc.put("nullbody", null, 404);
        GithubCacheService.CachedResponse resp = svc.get("nullbody");
        assertThat(resp).isNotNull();
        assertThat(resp.body()).isNull();
        assertThat(resp.status()).isEqualTo(404);
    }

    @Test
    void get_afterTtlExpiry_returnsNull() throws Exception {
        svc.put("expkey", "body", 200);
        // Inject an already-expired entry via reflection to avoid sleeping 60s
        Field cacheField = GithubCacheService.class.getDeclaredField("cache");
        cacheField.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, Object> cache = (Map<String, Object>) cacheField.get(svc);
        Object staleEntry = cache.get("expkey");
        // Replace with an expired entry using the record's constructor
        Class<?> entryClass = staleEntry.getClass();
        var ctor = entryClass.getDeclaredConstructors()[0];
        ctor.setAccessible(true);
        cache.put("expkey", ctor.newInstance("body", 200, Instant.now().minusSeconds(1)));
        assertThat(svc.get("expkey")).isNull();
    }

    @Test
    void lru_eviction_removesEldestEntry() throws Exception {
        // Fill cache to max (100) + 1 more; first entry should be evicted
        for (int i = 0; i < 100; i++) {
            svc.put("key-" + i, "body-" + i, 200);
        }
        // Access key-0 last so it is NOT the LRU for this batch; instead key-0 was the first inserted
        // After 100 inserts, we have keys 0..99. Add one more to trigger eviction of LRU entry.
        svc.put("key-100", "body-100", 200);
        // key-0 was the first inserted and not accessed since, so it should have been evicted
        assertThat(svc.get("key-0")).isNull();
        assertThat(svc.get("key-100")).isNotNull();
    }
}
