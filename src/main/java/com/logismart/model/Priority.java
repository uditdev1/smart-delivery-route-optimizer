package com.logismart.model;

/** Business priority of an order. Lower rank = more urgent. */
public enum Priority {
    HIGH("High", 0),
    MEDIUM("Medium", 1),
    LOW("Low", 2);

    public final String label;
    public final int rank;

    Priority(String label, int rank) {
        this.label = label;
        this.rank = rank;
    }

    /** Returns the matching priority, or null if the text is not High/Medium/Low. */
    public static Priority fromLabel(String text) {
        if (text == null) return null;
        for (Priority p : values()) {
            if (p.label.equalsIgnoreCase(text.trim())) return p;
        }
        return null;
    }
}
