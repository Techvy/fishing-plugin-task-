package com.pristinefish.bait;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Configurable lure item modifiers.
 */
public final class BaitVariant {
    private final String id;
    private final String displayMini;
    private final Material material;
    private final int customModelData;
    private final List<String> loreMini;
    private final int uses;
    private final double catchSpeedMultiplier;
    private final double luckBonusFlat;
    private final Set<String> eligibleRaritiesUppercase;
    private final Map<String, Double> rarityWeightOffsets;

    private BaitVariant(
            String id,
            String displayMini,
            Material material,
            int customModelData,
            List<String> loreMini,
            int uses,
            double catchSpeedMultiplier,
            double luckBonusFlat,
            Set<String> eligibleRaritiesUppercase,
            Map<String, Double> rarityWeightOffsets
    ) {
        this.id = id;
        this.displayMini = displayMini;
        this.material = material;
        this.customModelData = customModelData;
        this.loreMini = List.copyOf(loreMini);
        this.uses = uses;
        this.catchSpeedMultiplier = catchSpeedMultiplier;
        this.luckBonusFlat = luckBonusFlat;
        this.eligibleRaritiesUppercase = eligibleRaritiesUppercase;
        this.rarityWeightOffsets = Map.copyOf(rarityWeightOffsets);
    }

    public String id() {
        return id;
    }

    public String displayMini() {
        return displayMini;
    }

    public Material material() {
        return material;
    }

    public int customModelData() {
        return customModelData;
    }

    public List<String> loreMini() {
        return loreMini;
    }

    public int uses() {
        return uses;
    }

    public double catchSpeedMultiplier() {
        return catchSpeedMultiplier;
    }

    public double luckBonusFlat() {
        return luckBonusFlat;
    }

    public boolean allowsFishRarity(String rarityKey) {
        if (eligibleRaritiesUppercase.isEmpty()) {
            return true;
        }
        return eligibleRaritiesUppercase.contains(rarityKey.toUpperCase(Locale.ROOT));
    }

    public Map<String, Double> rarityWeightOffsets() {
        return rarityWeightOffsets;
    }

    public static Map<String, BaitVariant> loadAll(YamlConfiguration root, org.bukkit.plugin.java.JavaPlugin plugin) {
        org.bukkit.configuration.ConfigurationSection variants = root.getConfigurationSection("variants");
        Map<String, BaitVariant> out = new LinkedHashMap<>();
        if (variants == null) return out;

        for (String id : variants.getKeys(false)) {
            String p = "variants." + id;
            String disp = root.getString(p + ".display-name", "<yellow>" + id + "</yellow>");
            Material mat = Material.matchMaterial(root.getString(p + ".material", "STRING").toUpperCase(Locale.ROOT));
            if (mat == null || !mat.isItem()) {
                plugin.getLogger().warning("Bait " + id + ": invalid material, using STRING.");
                mat = Material.STRING;
            }
            int cmd = root.getInt(p + ".custom-model-data", 0);
            List<String> lore = root.getStringList(p + ".lore").stream().map(String::trim).collect(Collectors.toList());
            int uses = Math.max(1, root.getInt(p + ".uses", 16));
            double speedMul = clamp(root.getDouble(p + ".catch-speed-multiplier", 1), 0.15, 1.5);
            double luckBonus = Math.max(0, root.getDouble(p + ".luck-bonus-flat", 0));

            List<String> eligRaw = root.getStringList(p + ".eligible-rarities");
            Set<String> elig = eligRaw.stream()
                    .map(s -> s.toUpperCase(Locale.ROOT))
                    .collect(Collectors.toSet());

            Map<String, Double> rarityOffsets = new LinkedHashMap<>();
            if (root.isConfigurationSection(p + ".extra-rarity-weights")) {
                for (String key : Objects.requireNonNull(root.getConfigurationSection(p + ".extra-rarity-weights")).getKeys(false)) {
                    rarityOffsets.put(key.toUpperCase(Locale.ROOT), root.getDouble(p + ".extra-rarity-weights." + key));
                }
            }

            out.put(id, new BaitVariant(
                    id, disp, mat, cmd, lore, uses, speedMul, luckBonus, elig, rarityOffsets
            ));
        }
        return out;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.min(hi, Math.max(lo, v));
    }

    /** Heuristic recognise — used if an item misses NBT tagging. */
    public static List<BaitVariant> guessFromStack(Map<String, BaitVariant> defs, Material mat, Integer cmdMaybe) {
        List<BaitVariant> hits = new ArrayList<>();
        for (BaitVariant v : defs.values()) {
            if (v.material() != mat) continue;
            int cmd = v.customModelData();
            if (cmd == 0 && (cmdMaybe == null || cmdMaybe == 0)) {
                hits.add(v);
                continue;
            }
            if (cmdMaybe != null && cmdMaybe == cmd) {
                hits.add(v);
            }
        }
        return hits;
    }
}
