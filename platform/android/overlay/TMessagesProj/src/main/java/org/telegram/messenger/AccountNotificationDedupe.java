package org.telegram.messenger;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded per-account deduplication of notified, seen-in-chat, read, and
 * dismissed messages so delayed FCM pushes or re-synced updates never alert
 * twice for the same message.
 */
public final class AccountNotificationDedupe {
    private static final int MAX_ENTRIES_PER_ACCOUNT = 512;

    private static final class MessageKey {
        final long did;
        final int mid;
        MessageKey(long did, int mid) { this.did = did; this.mid = mid; }
        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof MessageKey)) return false;
            MessageKey other = (MessageKey) o;
            return did == other.did && mid == other.mid;
        }
        @Override public int hashCode() {
            return (int) (did ^ (did >>> 32)) * 31 + mid;
        }
    }

    private static final Map<Integer, LinkedHashMap<MessageKey, Boolean>> seenMessages = new HashMap<>();
    private static final Map<Integer, LinkedHashMap<Long, Boolean>> seenRandomIds = new HashMap<>();

    private AccountNotificationDedupe() {}

    private static <K> LinkedHashMap<K, Boolean> mapFor(Map<Integer, LinkedHashMap<K, Boolean>> root, int account) {
        LinkedHashMap<K, Boolean> map = root.get(account);
        if (map == null) {
            map = new LinkedHashMap<K, Boolean>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<K, Boolean> eldest) {
                    return size() > MAX_ENTRIES_PER_ACCOUNT;
                }
            };
            root.put(account, map);
        }
        return map;
    }

    public static synchronized void markSeen(int account, long channelOrZeroDid, int mid, long randomId) {
        if (account < 0) return;
        if (mid > 0) {
            mapFor(seenMessages, account).put(new MessageKey(channelOrZeroDid, mid), Boolean.TRUE);
        }
        if (randomId != 0) {
            mapFor(seenRandomIds, account).put(randomId, Boolean.TRUE);
        }
    }

    public static synchronized boolean wasSeen(int account, long channelOrZeroDid, int mid, long randomId) {
        if (account < 0) return false;
        if (mid > 0) {
            LinkedHashMap<MessageKey, Boolean> map = seenMessages.get(account);
            if (map != null && map.containsKey(new MessageKey(channelOrZeroDid, mid))) {
                return true;
            }
        }
        if (randomId != 0) {
            LinkedHashMap<Long, Boolean> map = seenRandomIds.get(account);
            if (map != null && map.containsKey(randomId)) {
                return true;
            }
        }
        return false;
    }

    public static synchronized void clear(int account) {
        seenMessages.remove(account);
        seenRandomIds.remove(account);
    }

    public static synchronized void clearAll() {
        seenMessages.clear();
        seenRandomIds.clear();
    }
}
