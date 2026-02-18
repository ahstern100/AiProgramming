package org.aiProgramming;

import java.util.concurrent.atomic.AtomicLong;

public class TokenBucket {
    private final AtomicLong maxTokens;
    private final AtomicLong refillRatePerMinute;
    private AtomicLong currentTokens;
    private long lastRefillTimestamp;

    public TokenBucket(long maxTokens, long refillRatePerMinute) {
        this.maxTokens = new AtomicLong(maxTokens);
        this.refillRatePerMinute = new AtomicLong(refillRatePerMinute);
        this.currentTokens = new AtomicLong(maxTokens);
        this.lastRefillTimestamp = System.currentTimeMillis();
    }

    public synchronized void forceSync(long remainingFromServer, long limitFromServer) {
        this.currentTokens.set(remainingFromServer);
        this.maxTokens.set(limitFromServer);
        this.refillRatePerMinute.set(limitFromServer);
        this.lastRefillTimestamp = System.currentTimeMillis();
        System.out.println("[Bucket] Sync complete. Tokens: " + remainingFromServer + "/" + limitFromServer);
    }

    public synchronized boolean tryConsume(long tokensNeeded) {
        refill();
        if (currentTokens.get() >= tokensNeeded) {
            currentTokens.addAndGet(-tokensNeeded);
            return true;
        }
        return false;
    }

    private void refill() {
        long now = System.currentTimeMillis();
        long delta = now - lastRefillTimestamp;
        long tokensToAdd = (delta * refillRatePerMinute.get()) / 60000;

        if (tokensToAdd > 0) {
            long newValue = Math.min(maxTokens.get(), currentTokens.get() + tokensToAdd);
            currentTokens.set(newValue);
            lastRefillTimestamp = now;
        }
    }

    public void waitForTokens(long tokensNeeded) throws InterruptedException {
        while (!tryConsume(tokensNeeded)) {
            long waitTime = calculateWaitTime(tokensNeeded);
            System.out.println("[Bucket] Throttling. Need " + tokensNeeded + " tokens. Waiting " + waitTime + "ms...");
            Thread.sleep(waitTime);
        }
    }

    private long calculateWaitTime(long tokensNeeded) {
        long missingTokens = tokensNeeded - currentTokens.get();
        return (missingTokens * 60000) / refillRatePerMinute.get() + 100;
    }
}
