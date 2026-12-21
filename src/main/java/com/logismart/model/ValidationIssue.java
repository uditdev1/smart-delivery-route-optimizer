package com.logismart.model;

/** A problem (ERROR) or note (INFO) found while loading or validating data. */
public final class ValidationIssue {
    public final String severity;   // "ERROR" or "INFO"
    public final String entity;     // "Order", "Vehicle", "Distance"
    public final String where;      // record id or row number
    public final String message;

    public ValidationIssue(String severity, String entity, String where, String message) {
        this.severity = severity;
        this.entity = entity;
        this.where = where;
        this.message = message;
    }

    public static ValidationIssue error(String entity, String where, String message) {
        return new ValidationIssue("ERROR", entity, where, message);
    }

    public static ValidationIssue info(String entity, String where, String message) {
        return new ValidationIssue("INFO", entity, where, message);
    }

    @Override
    public String toString() {
        return severity + " " + entity + " " + where + ": " + message;
    }
}
