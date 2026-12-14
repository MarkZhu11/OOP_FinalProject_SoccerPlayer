package com.oopfp.football.repository;

/** A required data file is missing, unreadable or has no header. The application cannot start without it. */
public class DataLoadException extends RuntimeException {

    public DataLoadException(String message) {
        super(message);
    }

    public DataLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
