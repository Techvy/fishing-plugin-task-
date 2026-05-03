package com.pristinefish.fishing;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Describes a configurable fish variant.
 */
public final class FishType {
    private final String id;
    private final String displayMini;
    private final Material material;
    private final int customModelData;
    private final String rarityLabel;
    private final int rarityTierScore;
    private final double baseWeight;
    private final double kgMin;
    private final double kgMax;
    private final double cmMin;
    private final double cmMax;
    private final List<FishingCondition> conditions;

    private FishType(
            String id,
            String displayMini,
            Material material,
            int customModelData,
            String rarityLabel,
            int rarityTierScore,
            double baseWeight,
            double kgMin,
            double kgMax,
            double cmMin,
            double cmMax,
            List<FishingCondition> conditions
    ) {
        this.id = id;
        this.displayMini = displayMini;
        this.material = material;
        this.customModelData = customModelData;
        this.rarityLabel = rarityLabel;
        this.rarityTierScore = rarityTierScore;
        this.baseWeight = baseWeight;
        this.kgMin = kgMin;
        this.kgMax = kgMax;
        this.cmMin = cmMin;
        this.cmMax = cmMax;
        this.conditions = List.copyOf(conditions);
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

    public String rarityLabel() {
        return rarityLabel;
    }

    public int rarityTierScore() {
        return rarityTierScore;
    }

    public double baseWeight() {
        return baseWeight;
    }

    public double kgMin() {
        return kgMin;
    }

    public double kgMax() {
        return kgMax;
    }

    public double cmMin() {
        return cmMin;
    }

    public double cmMax() {
        return cmMax;
    }

    public List<FishingCondition> conditions() {
        return conditions;
    }

    public double rollMassKg(java.util.concurrent.ThreadLocalRandom random) {
        return random.nextDouble(kgMin, Math.nextUp(kgMax));
    }

    public double rollLengthCm(java.util.concurrent.ThreadLocalRandom random) {
        return random.nextDouble(cmMin, Math.nextUp(cmMax));
    }

    public static Map<String, FishType> loadAll(
            org.bukkit.configuration.file.YamlConfiguration root,
            org.bukkit.plugin.java.JavaPlugin plugin
    ) {
        Map<String, Integer> order = new LinkedHashMap<>();
        if (root.contains("order")) {
            for (String key : root.getConfigurationSection("order").getKeys(false)) {
                order.put(key.toUpperCase(Locale.ROOT), root.getInt("order." + key));
            }
        }
        if (order.isEmpty()) {
            order.put("COMMON", 0);
            order.put("UNCOMMON", 1);
            order.put("RARE", 2);
            order.put("EPIC", 3);
            order.put("MYTHIC", 4);
        }

        org.bukkit.configuration.ConfigurationSection species = root.getConfigurationSection("species");
        if (species == null) {
            return Map.of();
        }

        Map<String, FishType> out = new LinkedHashMap<>();
        for (String id : species.getKeys(false)) {
            String path = "species." + id;
            String display = root.getString(path + ".display-name", "<white>" + id + "</white>");
            Material mat = Material.matchMaterial(root.getString(path + ".material", "COD").toUpperCase(Locale.ROOT));
            if (mat == null || !mat.isItem()) {
                plugin.getLogger().warning("Fish " + id + " has invalid material, falling back to COD.");
                mat = Material.COD;
            }
            int cmd = root.getInt(path + ".custom-model-data", 0);
            String rarity = root.getString(path + ".rarity", "COMMON").toUpperCase(Locale.ROOT);
            int tier = order.getOrDefault(rarity, 0);
            double baseW = root.getDouble(path + ".base-weight", 10.0);
            double wMin = root.getDouble(path + ".weight-kg.min", 0.1);
            double wMax = root.getDouble(path + ".weight-kg.max", 1.0);
            double lMin = root.getDouble(path + ".length-cm.min", 10);
            double lMax = root.getDouble(path + ".length-cm.max", 40);
            List<Map<?, ?>> rawConds = root.getMapList(path + ".conditions");
            List<FishingCondition> conds = ConditionParser.parseList(rawConds, plugin, id);
            out.put(id, new FishType(
                    id,
                    display,
                    mat,
                    cmd,
                    rarity,
                    tier,
                    baseW,
                    wMin,
                    wMax,
                    lMin,
                    lMax,
                    conds
            ));
        }
        return out;
    }

    public static final class ConditionParser {
        private ConditionParser() {
        }

        static List<FishingCondition> parseList(List<Map<?, ?>> raw, org.bukkit.plugin.java.JavaPlugin plugin, String fishId) {
            if (raw == null || raw.isEmpty()) {
                return List.of(ctx -> true);
            }
            List<FishingCondition> list = new ArrayList<>();
            for (Map<?, ?> map : raw) {
                if (map == null) continue;
                Object t = map.get("type");
                if (t == null) {
                    plugin.getLogger().warning("Fish " + fishId + " has condition without type, skipped.");
                    continue;
                }
                String type = String.valueOf(t).toLowerCase(Locale.ROOT);
                FishingCondition c = switch (type) {
                    case "always" -> ctx -> true;
                    case "biome" -> parseBiome(map, plugin, fishId);
                    case "weather" -> parseWeather(map, plugin, fishId);
                    case "time_ticks" -> parseTime(map, plugin, fishId);
                    case "world" -> parseWorld(map, plugin, fishId);
                    case "lunar_phase" -> parseLunar(map, plugin, fishId);
                    case "elevation", "y", "height" -> parseElevation(map, plugin, fishId);
                    default -> {
                        plugin.getLogger().warning("Fish " + fishId + " unknown condition type " + type + ", ignored.");
                        yield ctx -> true;
                    }
                };
                list.add(c);
            }
            return list;
        }

        private static FishingCondition parseBiome(Map<?, ?> map, org.bukkit.plugin.java.JavaPlugin plugin, String fishId) {
            List<String> keys = stringList(map.get("biomes"));
            if (keys.isEmpty()) {
                plugin.getLogger().warning("Fish " + fishId + " biome condition missing biomes list.");
                return ctx -> false;
            }
            List<org.bukkit.NamespacedKey> wanted = new ArrayList<>();
            for (String k : keys) {
                org.bukkit.NamespacedKey nk = org.bukkit.NamespacedKey.fromString(k);
                if (nk == null) {
                    plugin.getLogger().warning("Fish " + fishId + " bad biome key " + k);
                } else {
                    wanted.add(nk);
                }
            }
            return ctx -> wanted.contains(ctx.biome().getKey());
        }

        private static FishingCondition parseWeather(Map<?, ?> map, org.bukkit.plugin.java.JavaPlugin plugin, String fishId) {
            List<String> keys = stringList(map.get("any-of"));
            if (keys.isEmpty()) {
                keys = stringList(map.get("values"));
            }
            if (keys.isEmpty()) {
                plugin.getLogger().warning("Fish " + fishId + " weather condition empty.");
                return ctx -> false;
            }
            EnumMap<WorldWeather, Boolean> allow = new EnumMap<>(WorldWeather.class);
            for (String k : keys) {
                allow.put(WorldWeather.parse(k), true);
            }
            return ctx -> allow.containsKey(ctx.weatherKind()) && Boolean.TRUE.equals(allow.get(ctx.weatherKind()));
        }

        private static FishingCondition parseTime(Map<?, ?> map, org.bukkit.plugin.java.JavaPlugin plugin, String fishId) {
            long min = readNumber(map.get("min-inclusive"), 0L);
            long max = readNumber(map.get("max-inclusive"), 24000L);
            if (max < min) {
                plugin.getLogger().warning("Fish " + fishId + " time_ticks max < min, swapping.");
                long t = min;
                min = max;
                max = t;
            }
            long fMin = min;
            long fMax = max;
            return ctx -> {
                long time = ctx.worldTimeTicks() % 24000L;
                if (fMin <= fMax) {
                    return time >= fMin && time <= fMax;
                }
                // window wraps past midnight
                return time >= fMin || time <= fMax;
            };
        }

        private static FishingCondition parseWorld(Map<?, ?> map, org.bukkit.plugin.java.JavaPlugin plugin, String fishId) {
            List<String> names = stringList(map.get("worlds"));
            if (names.isEmpty()) {
                plugin.getLogger().warning("Fish " + fishId + " world condition empty.");
                return ctx -> false;
            }
            List<String> lower = names.stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
            return ctx -> lower.contains(ctx.world().getName().toLowerCase(Locale.ROOT));
        }

        private static FishingCondition parseLunar(Map<?, ?> map, org.bukkit.plugin.java.JavaPlugin plugin, String fishId) {
            List<Integer> phases = new ArrayList<>();
            Object raw = map.get("phases");
            if (raw instanceof List<?> list) {
                for (Object o : list) {
                    if (o instanceof Number n) phases.add(n.intValue());
                }
            }
            if (phases.isEmpty()) {
                plugin.getLogger().warning("Fish " + fishId + " lunar_phase empty.");
                return ctx -> false;
            }
            return ctx -> phases.contains(ctx.lunarPhaseOrdinal());
        }

        private static FishingCondition parseElevation(Map<?, ?> map, org.bukkit.plugin.java.JavaPlugin plugin, String fishId) {
            int rawLow = readInt(map.get("y-min"), -64);
            int rawHigh = readInt(map.get("y-max"), 320);
            final int yMin;
            final int yMax;
            if (rawHigh < rawLow) {
                plugin.getLogger().warning("Fish " + fishId + " elevation max < min, swapping.");
                yMin = rawHigh;
                yMax = rawLow;
            } else {
                yMin = rawLow;
                yMax = rawHigh;
            }
            return ctx -> {
                int y = ctx.blockY();
                return y >= yMin && y <= yMax;
            };
        }

        private static long readNumber(Object raw, long fallback) {
            return raw instanceof Number n ? n.longValue() : fallback;
        }

        private static int readInt(Object raw, int fallback) {
            return raw instanceof Number n ? n.intValue() : fallback;
        }

        private static List<String> stringList(Object raw) {
            if (!(raw instanceof List<?> list)) {
                return List.of();
            }
            List<String> out = new ArrayList<>();
            for (Object o : list) {
                if (o != null) out.add(String.valueOf(o));
            }
            return out;
        }
    }

    public static boolean matchesEnvironment(FishType type, FishingContext ctx) {
        for (FishingCondition c : type.conditions()) {
            if (!c.test(ctx)) {
                return false;
            }
        }
        return true;
    }

    public static List<FishType> sortedByRarityThenId(Map<String, FishType> all) {
        return all.values().stream()
                .sorted(Comparator.comparingInt(FishType::rarityTierScore).reversed().thenComparing(FishType::id))
                .toList();
    }
}
