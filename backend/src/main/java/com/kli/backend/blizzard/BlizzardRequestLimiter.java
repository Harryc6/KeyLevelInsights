package com.kli.backend.blizzard;

import org.apache.commons.lang3.time.DurationFormatUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.TimeUnit;

@Component
public class BlizzardRequestLimiter {

    private static final Logger log = LoggerFactory.getLogger(BlizzardRequestLimiter.class);

    private static final int REQUESTS_PER_SECOND = 100;

    private static final int REQUESTS_PER_HOUR = 36_000;

    private static final long SPACING_NANOS = TimeUnit.SECONDS.toNanos(1) / REQUESTS_PER_SECOND;

    private static final long HOUR_NANOS = TimeUnit.HOURS.toNanos(1);

    private static final long LOG_INTERVAL_NANOS = TimeUnit.MINUTES.toNanos(5);

    private static final long SIGNIFICANT_WAIT_NANOS = TimeUnit.SECONDS.toNanos(5);

    private final Deque<Long> requests = new ArrayDeque<>(REQUESTS_PER_HOUR);

    private long lastQuotaLog = System.nanoTime();

    private Long quotaExhaustedSince;

    public synchronized void acquire() {
        long remaining;

        while ((remaining = tryAcquire(System.nanoTime())) > 0) {
            try {
                TimeUnit.NANOSECONDS.timedWait(this, remaining);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting to call Blizzard", e);
            }
        }
    }

    /**
     * Attempts to acquire a request permit.
     *
     * @return zero if granted, otherwise the remaining wait in nanoseconds
     */
    private long tryAcquire(long now) {
        while (!requests.isEmpty() && now - requests.getFirst() >= HOUR_NANOS) {
            requests.removeFirst();
        }

        long spacingRemaining = requests.isEmpty() ? 0 : SPACING_NANOS - (now - requests.getLast());
        long hourlyRemaining = requests.size() < REQUESTS_PER_HOUR ? 0 : HOUR_NANOS - (now - requests.getFirst());
        long remaining = Math.max(spacingRemaining, hourlyRemaining);

        logQuota(now, hourlyRemaining);

        if (remaining > 0) return remaining;

        requests.addLast(now);
        return 0;
    }

    private void logQuota(long now, long hourlyRemaining) {
        int used = requests.size();
        int available = REQUESTS_PER_HOUR - used;

        if (hourlyRemaining >= SIGNIFICANT_WAIT_NANOS && quotaExhaustedSince == null) {
            quotaExhaustedSince = now;
            log.warn("Blizzard API hourly quota exhausted: used={}/{} nextPermitIn={}",
                    used, REQUESTS_PER_HOUR, DurationFormatUtils.formatDurationHMS(TimeUnit.NANOSECONDS.toMillis(hourlyRemaining)));
        }

        if (hourlyRemaining <= 0 && quotaExhaustedSince != null) {
            long elapsed = now - quotaExhaustedSince;
            quotaExhaustedSince = null;
            log.info("Blizzard API hourly quota permits available again: elapsed={}",
                    DurationFormatUtils.formatDurationHMS(TimeUnit.NANOSECONDS.toMillis(elapsed)));
        }

        if (now - lastQuotaLog >= LOG_INTERVAL_NANOS) {
            lastQuotaLog = now;
            log.info("Blizzard API quota: used={}/{} remaining={} / {}%", used, REQUESTS_PER_HOUR, available, available * 100 / REQUESTS_PER_HOUR);
        }
    }

}
