package io.github.suunxh.housingteleporthelper.core;

public enum PracticeMode {
    NONE(""), REAL("Real Practice"), LOCAL("Local Practice");
    private final String label;
    PracticeMode(String label) { this.label = label; }
    public String label() { return label; }
}
