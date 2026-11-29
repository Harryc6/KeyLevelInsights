package com.kli.backend.blizzard.enums;

public enum SpecRole {
    TANK("Tank"),
    HEALER("Healer"),
    DAMAGE("Damage");

    private final String role;

    SpecRole(String role) {
        this.role = role;
    }

    public String getRole() {
        return this.role;
    }

}
