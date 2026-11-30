package com.example.moler.exception;

/**
 * A company has VAT or payroll enabled, but dbo.tatimet has no valid rate for the date.
 * This is a setup error on the server side, not a bad request.
 */
public class TatimetMungojneException extends RuntimeException {

    public TatimetMungojneException(String message) {
        super(message);
    }
}
