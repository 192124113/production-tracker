package com.indiaps.tracker;

import java.util.List;
import java.util.Optional;

/** Storage contract. The service depends on this so it can be unit tested without DynamoDB. */
public interface EntryRepository {
    /** @throws DuplicateEntryException if machine + date + hour already exists */
    void create(Entry e);
    List<Entry> listByMachineAndDate(String machineId, String date);
    Optional<Entry> findById(String entryId);
    void updateQuantities(Entry e);
    void delete(Entry e);
}
