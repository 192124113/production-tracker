package com.indiaps.tracker;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** All business rules live here, not in the handler. */
public class EntryService {
    static final Set<String> MACHINES = Set.of("IMM-01", "IMM-02", "IMM-03");
    private final EntryRepository repo;

    public EntryService(EntryRepository repo) { this.repo = repo; }

    public Entry create(Entry e) {
        validateMachine(e.machineId);                       // rule 2
        validateDate(e.shiftDate);
        if (e.hour == null || e.hour < 0 || e.hour > 23)
            throw new ValidationException("hour must be between 0 and 23");
        validateQuantities(e);                              // rule 1
        e.entryId = UUID.randomUUID().toString();
        repo.create(e);                                     // rule 3: enforced by DynamoDB condition
        return e;
    }

    public List<Entry> list(String machineId, String date) {
        validateMachine(machineId);
        validateDate(date);
        return repo.listByMachineAndDate(machineId, date);
    }

    /** Only producedQty and rejectedQty can change; machine/date/hour are part of the primary key. */
    public Entry update(String entryId, Entry changes) {
        validateQuantities(changes);
        Entry existing = repo.findById(entryId)
            .orElseThrow(() -> new NotFoundException("Entry not found: " + entryId));
        existing.producedQty = changes.producedQty;
        existing.rejectedQty = changes.rejectedQty;
        repo.updateQuantities(existing);
        return existing;
    }

    public void delete(String entryId) {
        Entry existing = repo.findById(entryId)
            .orElseThrow(() -> new NotFoundException("Entry not found: " + entryId));
        repo.delete(existing);
    }

    private void validateMachine(String id) {
        if (id == null || !MACHINES.contains(id))
            throw new ValidationException("machineId must be one of IMM-01, IMM-02, IMM-03");
    }

    private void validateDate(String d) {
        try { LocalDate.parse(d); }
        catch (Exception ex) { throw new ValidationException("date must be in yyyy-MM-dd format"); }
    }

    private void validateQuantities(Entry e) {
        if (e.producedQty == null || e.producedQty < 0)
            throw new ValidationException("producedQty must be 0 or more");
        if (e.rejectedQty == null || e.rejectedQty < 0)
            throw new ValidationException("rejectedQty must be 0 or more");
        if (e.rejectedQty > e.producedQty)
            throw new ValidationException("rejectedQty cannot be more than producedQty");
    }
}
