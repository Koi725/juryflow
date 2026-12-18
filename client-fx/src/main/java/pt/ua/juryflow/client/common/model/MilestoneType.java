package pt.ua.juryflow.client.common.model;

public enum MilestoneType {
    INTERMEDIATE("Intermediate"),
    FINAL("Final");

    private final String label;

    MilestoneType(String label) {
        this.label = label;
    }

    /** The text people read: "Intermediate" or "Final". */
    public String label() {
        return label;
    }
}
