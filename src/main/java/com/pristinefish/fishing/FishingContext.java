package com.pristinefish.fishing;

import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.entity.Player;

/**
 * Immutable snapshot describing the player's environment at catch time for condition evaluation.
 */
public record FishingContext(
        Player player,
        World world,
        Biome biome,
        WorldWeather weatherKind,
        long worldTimeTicks,
        int blockY,
        int lunarPhaseOrdinal
) {
}
