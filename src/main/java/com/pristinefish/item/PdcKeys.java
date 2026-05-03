package com.pristinefish.item;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public record PdcKeys(
        NamespacedKey fishSpecies,
        NamespacedKey fishKg,
        NamespacedKey fishCm,
        NamespacedKey fishRarityLabel,
        NamespacedKey baitId,
        NamespacedKey baitUses,
        NamespacedKey taggedBaitMarker
) {
    public static PdcKeys plugin(JavaPlugin plugin) {
        return new PdcKeys(
                pluginKey(plugin, "fish_species"),
                pluginKey(plugin, "fish_mass_kg"),
                pluginKey(plugin, "fish_length_cm"),
                pluginKey(plugin, "fish_rarity_label"),
                pluginKey(plugin, "rod_bait_id"),
                pluginKey(plugin, "rod_bait_uses_left"),
                pluginKey(plugin, "rod_bait_tagged_marker")
        );
    }

    private static NamespacedKey pluginKey(JavaPlugin plugin, String id) {
        return new NamespacedKey(plugin, id);
    }
}
