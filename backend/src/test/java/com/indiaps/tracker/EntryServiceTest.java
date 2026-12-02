package com.indiaps.tracker;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EntryServiceTest {
    private EntryService service;

    @BeforeEach
    void setUp() { service = new EntryService(new InMemoryEntryRepository()); }

    private Entry entry(String machine, int hour, int produced, int rejected) {
        Entry e = new Entry();
        e.machineId = machine; e.shiftDate = "2026-12-01";
        e.hour = hour; e.producedQty = produced; e.rejectedQty = rejected;
        return e;
    }

    // ---- Rule 1: rejectedQty <= producedQty
    @Test void rejectsWhenRejectedMoreThanProduced() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.create(entry("IMM-01", 10, 100, 101)));
        assertEquals("rejectedQty cannot be more than producedQty", ex.getMessage());
    }
    @Test void allowsRejectedEqualToProduced() {
        assertDoesNotThrow(() -> service.create(entry("IMM-01", 10, 100, 100)));
    }
    @Test void updateAlsoEnforcesRule1() {
        Entry saved = service.create(entry("IMM-01", 10, 100, 5));
        Entry changes = entry("IMM-01", 10, 50, 60);
        assertThrows(ValidationException.class, () -> service.update(saved.entryId, changes));
    }

    // ---- Rule 2: machineId must be one of the 3 machines
    @Test void rejectsUnknownMachine() {
        assertThrows(ValidationException.class, () -> service.create(entry("IMM-99", 10, 100, 5)));
    }
    @Test void acceptsAllThreeMachines() {
        for (String m : List.of("IMM-01", "IMM-02", "IMM-03"))
            assertDoesNotThrow(() -> service.create(entry(m, 10, 100, 5)));
    }
    @Test void listRejectsUnknownMachine() {
        assertThrows(ValidationException.class, () -> service.list("IMM-04", "2026-12-01"));
    }

    // ---- Rule 3: one entry per machine, date, hour (the real guarantee is the DynamoDB condition)
    @Test void rejectsDuplicateMachineDateHour() {
        service.create(entry("IMM-01", 10, 100, 5));
        assertThrows(DuplicateEntryException.class, () -> service.create(entry("IMM-01", 10, 200, 7)));
    }
    @Test void sameHourOnDifferentMachineIsAllowed() {
        service.create(entry("IMM-01", 10, 100, 5));
        assertDoesNotThrow(() -> service.create(entry("IMM-02", 10, 100, 5)));
    }

    // ---- Other field rules
    @Test void rejectsHourOutOfRange() {
        assertThrows(ValidationException.class, () -> service.create(entry("IMM-01", 24, 100, 5)));
        assertThrows(ValidationException.class, () -> service.create(entry("IMM-01", -1, 100, 5)));
    }
    @Test void rejectsNegativeQuantities() {
        assertThrows(ValidationException.class, () -> service.create(entry("IMM-01", 1, -1, 0)));
    }

    // ---- CRUD flow
    @Test void updateAndDeleteWork() {
        Entry saved = service.create(entry("IMM-01", 10, 100, 5));
        Entry changes = entry("IMM-01", 10, 120, 6);
        Entry updated = service.update(saved.entryId, changes);
        assertEquals(120, updated.producedQty);
        service.delete(saved.entryId);
        assertTrue(service.list("IMM-01", "2026-12-01").isEmpty());
        assertThrows(NotFoundException.class, () -> service.delete(saved.entryId));
    }
}
