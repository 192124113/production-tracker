package com.indiaps.tracker;
/** Maps to HTTP 400. */
public class ValidationException extends RuntimeException {
    public ValidationException(String m) { super(m); }
}
