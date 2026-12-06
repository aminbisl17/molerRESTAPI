package com.example.moler.exception;

/** The action conflicts with the current state (e.g. offer already answered) -> 409. */
public class KonfliktException extends RuntimeException {

    public KonfliktException(String message) {
        super(message);
    }
}
