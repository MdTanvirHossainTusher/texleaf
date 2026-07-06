package com.tesseract.texleaf.model.enums;

public enum ProjectRole {
    OWNER(3), EDITOR(2), VIEWER(1);

    private final int rank;

    ProjectRole(int rank) { this.rank = rank; }

    public boolean atLeast(ProjectRole other) {
        return this.rank >= other.rank;
    }
}
