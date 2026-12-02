package com.indiaps.tracker;

import java.util.*;

/** Test double that behaves like DynamoDB: one item per machine + date + hour. */
class InMemoryEntryRepository implements EntryRepository {
    private final Map<String, Entry> byKey = new HashMap<>();
    private String key(Entry e) { return e.machineId + "|" + e.shiftDate + "|" + e.hour; }

    public void create(Entry e) {
        if (byKey.containsKey(key(e)))
            throw new DuplicateEntryException("Entry already exists for this machine, date and hour");
        byKey.put(key(e), e);
    }
    public List<Entry> listByMachineAndDate(String m, String d) {
        return byKey.values().stream()
            .filter(e -> e.machineId.equals(m) && e.shiftDate.equals(d))
            .sorted(Comparator.comparing(e -> e.hour)).toList();
    }
    public Optional<Entry> findById(String id) {
        return byKey.values().stream().filter(e -> e.entryId.equals(id)).findFirst();
    }
    public void updateQuantities(Entry e) { byKey.put(key(e), e); }
    public void delete(Entry e) { byKey.remove(key(e)); }
}
