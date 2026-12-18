package com.example.moler.exception;

/** A message (e.g. an OTP code) could not be sent through the outside service -> 503. */
public class DergimiDeshtoiException extends RuntimeException {

    public DergimiDeshtoiException(String message) {
        super(message);
    }

    public DergimiDeshtoiException(String message, Throwable cause) {
        super(message, cause);
    }
}
