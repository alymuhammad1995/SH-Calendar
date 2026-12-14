package com.aly.hijricalendar;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * How a file from the account is combined with what is on the phone.
 *
 * Union, not replacement, and the newer copy of an id wins. That is only possible because each
 * occasion now carries the time it was last changed: without it the app cannot tell an edited
 * copy from a stale one, and the only safe choices would be to lose the edits or to duplicate
 * every occasion.
 *
 * A deletion beats an occasion unless the occasion was edited after the deletion. That is what
 * makes a restore on a second phone unable to bring back something the user deleted.
 *
 * Pure logic, tested on a plain JVM.
 */
public final class CloudMerge {

    /** What a merge did, so the screen can say something true about it. */
    public static final class Result {
        public final List<PersonalEntries.Entry> entries;
        public int added;
        public int updated;
        public int removed;
        public int kept;

        Result(List<PersonalEntries.Entry> entries) {
            this.entries = entries;
        }

        public int changed() {
            return added + updated + removed;
        }
    }

    private CloudMerge() {}

    public static Result merge(List<PersonalEntries.Entry> local, List<PersonalEntries.Entry> remote,
                               List<CloudCodec.Tombstone> tombstones) {
        Map<String, PersonalEntries.Entry> localById = new LinkedHashMap<String, PersonalEntries.Entry>();
        List<String> order = new ArrayList<String>();
        if (local != null) {
            for (PersonalEntries.Entry entry : local) {
                if (entry == null || entry.id == null || entry.id.length() == 0) continue;
                if (localById.containsKey(entry.id)) continue;   // dedupe by id, first wins
                localById.put(entry.id, entry);
                order.add(entry.id);
            }
        }
        Map<String, PersonalEntries.Entry> remoteById = new LinkedHashMap<String, PersonalEntries.Entry>();
        if (remote != null) {
            for (PersonalEntries.Entry entry : remote) {
                if (entry == null || entry.id == null || entry.id.length() == 0) continue;
                PersonalEntries.Entry known = remoteById.get(entry.id);
                if (known == null || entry.updatedAt > known.updatedAt) remoteById.put(entry.id, entry);
            }
        }
        Map<String, Long> deleted = new LinkedHashMap<String, Long>();
        if (tombstones != null) {
            for (CloudCodec.Tombstone stone : tombstones) {
                if (stone == null || stone.id.length() == 0) continue;
                Long known = deleted.get(stone.id);
                if (known == null || stone.at > known.longValue()) deleted.put(stone.id, Long.valueOf(stone.at));
            }
        }

        Result result = new Result(new ArrayList<PersonalEntries.Entry>());
        for (String id : order) {
            PersonalEntries.Entry mine = localById.get(id);
            PersonalEntries.Entry theirs = remoteById.remove(id);
            Long removedAt = deleted.get(id);
            PersonalEntries.Entry winner = mine;
            if (theirs != null && theirs.updatedAt > mine.updatedAt) {
                winner = theirs;
                result.updated++;
            }
            if (removedAt != null && removedAt.longValue() >= winner.updatedAt) {
                result.removed++;
                continue;
            }
            result.entries.add(winner);
            result.kept++;
        }
        for (PersonalEntries.Entry theirs : remoteById.values()) {
            Long removedAt = deleted.get(theirs.id);
            if (removedAt != null && removedAt.longValue() >= theirs.updatedAt) {
                result.removed++;
                continue;
            }
            result.entries.add(theirs);
            result.added++;
        }
        return result;
    }
}
