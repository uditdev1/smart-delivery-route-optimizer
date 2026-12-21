package com.logismart.service;

/** Thrown when an input file is missing, empty or has the wrong structure. */
public class DataException extends RuntimeException {
    public DataException(String message) {
        super(message);
    }

    public DataException(String message, Throwable cause) {
        super(message, cause);
    }
}
