package com.xbank.cex.signatureservice.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class RateLimitingService {
    private static final Logger logger = LoggerFactory.getLogger(RateLimitingService.class);

    @Value("${app.rate.limiting.enabled:true}")
    private boolean rateLimitingEnabled;

    @Value("${app.rate.limiting.max.requests.per.minute:100}")
    private int maxRequestsPerMinute;

    @Value("${app.rate.limiting.max.requests.per.hour:1000}")
    private int maxRequestsPerHour;

    private final ConcurrentHashMap<String, RequestCounter> requestCounters = new ConcurrentHashMap<>();

    public boolean isAllowed(String clientId) {
        if (!rateLimitingEnabled) {
            return true;
        }

        try {
            RequestCounter counter = requestCounters.computeIfAbsent(clientId, k -> new RequestCounter());
            return counter.isAllowed();
        } catch (Exception e) {
            logger.error("Rate limiting check failed for client {}: {}", clientId, e.getMessage());
            // In case of error, allow the request but log the issue
            return true;
        }
    }

    public void recordRequest(String clientId) {
        if (!rateLimitingEnabled) {
            return;
        }

        try {
            RequestCounter counter = requestCounters.computeIfAbsent(clientId, k -> new RequestCounter());
            counter.recordRequest();
        } catch (Exception e) {
            logger.error("Failed to record request for client {}: {}", clientId, e.getMessage());
        }
    }

    private class RequestCounter {
        private final AtomicInteger minuteCount = new AtomicInteger(0);
        private final AtomicInteger hourCount = new AtomicInteger(0);
        private LocalDateTime lastMinuteReset = LocalDateTime.now();
        private LocalDateTime lastHourReset = LocalDateTime.now();

        public synchronized boolean isAllowed() {
            LocalDateTime now = LocalDateTime.now();
            
            // Reset minute counter if needed
            if (now.isAfter(lastMinuteReset.plusMinutes(1))) {
                minuteCount.set(0);
                lastMinuteReset = now;
            }
            
            // Reset hour counter if needed
            if (now.isAfter(lastHourReset.plusHours(1))) {
                hourCount.set(0);
                lastHourReset = now;
            }
            
            return minuteCount.get() < maxRequestsPerMinute && hourCount.get() < maxRequestsPerHour;
        }

        public synchronized void recordRequest() {
            LocalDateTime now = LocalDateTime.now();
            
            // Reset counters if needed
            if (now.isAfter(lastMinuteReset.plusMinutes(1))) {
                minuteCount.set(0);
                lastMinuteReset = now;
            }
            
            if (now.isAfter(lastHourReset.plusHours(1))) {
                hourCount.set(0);
                lastHourReset = now;
            }
            
            minuteCount.incrementAndGet();
            hourCount.incrementAndGet();
            
            logger.debug("Request recorded for client. Minute: {}, Hour: {}", 
                       minuteCount.get(), hourCount.get());
        }
    }
} 