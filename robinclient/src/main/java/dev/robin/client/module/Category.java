package dev.robin.client.module;

public enum Category {
    HUD("HUD"),
    PVP("PvP"),
    PERFORMANCE("Performance"),
    VISUAL("Visual"),
    UTILITY("Utility"),
    SYSTEM("System"); // hidden from the module list (theme, crosshair editor state)

    public final String display;
    Category(String display) { this.display = display; }
}
