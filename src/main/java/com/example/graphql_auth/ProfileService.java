package com.example.graphql_auth;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class ProfileService {

    private final AtomicInteger dbCalls = new AtomicInteger(0);
    private final AtomicInteger totalRequests = new AtomicInteger(0);

    // Call this from the controller on every profile request
    public void recordRequest() {
        totalRequests.incrementAndGet();
    }

    // Cached by username: only runs on a cache miss
    @Cacheable(value = "profiles", key = "#username", sync = true)
    public UserProfile getProfile(String username) {
        int callNumber = dbCalls.incrementAndGet();
        System.out.println(">>> HITTING DB for user=" + username + " (DB call #" + callNumber + ")");

        // Simulate a slow database query (1.5 seconds)
        try {
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        return new UserProfile(
                username,
                "Authenticated successfully as " + username,
                callNumber,
                Instant.now().toString());
    }

    public CacheStats getCacheStats() {
        int total = totalRequests.get();
        int db = dbCalls.get();
        int hits = Math.max(0, total - db);
        return new CacheStats(total, db, hits);
    }

    public record UserProfile(String username, String message, int dbCallNumber, String fetchedAt) {
    }

    public record CacheStats(int totalRequests, int dbCalls, int cacheHits) {
    }
}