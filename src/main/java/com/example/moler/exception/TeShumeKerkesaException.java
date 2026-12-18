package com.example.moler.exception;

/** Too many requests in a short time (e.g. OTP codes for one number) -> 429. */
public class TeShumeKerkesaException extends RuntimeException {

    public TeShumeKerkesaException(String message) {
        super(message);
    }
}
