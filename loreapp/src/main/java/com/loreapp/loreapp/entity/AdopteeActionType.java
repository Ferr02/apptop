package com.loreapp.loreapp.entity;

/** What a member can do with an adoptee, and the points each action gives. */
public enum AdopteeActionType {
    SIGHTING(1),      // Avistament
    INTERACTION(2),   // Interacció
    MASTERCLASS(3);   // Masterclass

    private final int points;

    AdopteeActionType(int points) { this.points = points; }

    public int getPoints() { return points; }
}
