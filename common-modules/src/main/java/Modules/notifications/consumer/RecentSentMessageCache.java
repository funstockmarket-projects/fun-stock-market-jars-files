package Modules.notifications.consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

final class RecentSentMessageCache {

    private static final Logger log = LoggerFactory.getLogger(RecentSentMessageCache.class);
    private static final long SENT_TTL_NANOS = 24L * 60L * 60L * 1_000_000_000L;
    private static final long PROCESSING_TTL_NANOS = 10L * 60L * 1_000_000_000L;
    private static final int MAX_ENTRIES = 10_000;

    private final Map<String, Entry> entries = new HashMap<>();

    synchronized boolean claim(String messageId) {
        long now = System.nanoTime();
        pruneExpired(now);
        if (entries.containsKey(messageId)) {
            log.info("Message deduplication hit [messageId={}, outcome=duplicate]", messageId);
            return false;
        }
        if (entries.size() >= MAX_ENTRIES) {
            Iterator<String> keys = entries.keySet().iterator();
            if (keys.hasNext()) {
                String evictedMessageId = keys.next();
                entries.remove(evictedMessageId);
                log.warn("Deduplication cache capacity reached [evictedMessageId={}, maxEntries={}]",
                        evictedMessageId, MAX_ENTRIES);
            }
        }
        entries.put(messageId, new Entry(now + PROCESSING_TTL_NANOS, false));
        return true;
    }

    synchronized void markSent(String messageId) {
        entries.put(messageId, new Entry(System.nanoTime() + SENT_TTL_NANOS, true));
        log.debug("Deduplication cache marked sent [messageId={}]", messageId);
    }

    synchronized void release(String messageId) {
        Entry entry = entries.get(messageId);
        if (entry != null && !entry.sent) {
            entries.remove(messageId);
            log.info("Deduplication cache claim released [messageId={}, reason=processing_failed]", messageId);
        }
    }

    private void pruneExpired(long now) {
        entries.entrySet().removeIf(entry -> entry.getValue().expiresAtNanos <= now);
    }

    private static final class Entry {
        private final long expiresAtNanos;
        private final boolean sent;

        private Entry(long expiresAtNanos, boolean sent) {
            this.expiresAtNanos = expiresAtNanos;
            this.sent = sent;
        }
    }
}
