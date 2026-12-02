package com.indiaps.tracker;
/** Maps to HTTP 409. */
public class DuplicateEntryException extends RuntimeException {
    public DuplicateEntryException(String m) { super(m); }
}
