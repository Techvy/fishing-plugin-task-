package com.pristinefish.fishing;

import org.bukkit.World;

public enum WorldWeather {
    CLEAR,
    RAIN,
    THUNDER;

    public static WorldWeather fromWorld(World world) {
        if (world.isThundering()) return THUNDER;
        if (world.hasStorm()) return RAIN;
        return CLEAR;
    }

    /** Accepts lowercase keys from YAML: rain, thunder, clear */
    public static WorldWeather parse(String raw) {
        return switch (raw.trim().toLowerCase()) {
            case "rain" -> RAIN;
            case "thunder", "storm" -> THUNDER;
            default -> CLEAR;
        };
    }
}
