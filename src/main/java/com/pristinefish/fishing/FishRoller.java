package com.pristinefish.fishing;

import com.pristinefish.bait.BaitVariant;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/** Weighted raffle that respects baits + Luck of the Sea luck. */
public final class FishRoller {

    private FishRoller() {
    }

    public static FishType rollFish(
            Map<String, FishType> catalogue,
            FishingContext ctx,
            ItemStack rod,
            BaitVariant baitOpt
    ) {
        List<FishType> eligible = new ArrayList<>();
        for (FishType candidate : catalogue.values()) {
            if (!FishType.matchesEnvironment(candidate, ctx)) {
                continue;
            }
            if (baitOpt != null && !baitOpt.allowsFishRarity(candidate.rarityLabel())) {
                continue;
            }
            eligible.add(candidate);
        }

        ThreadLocalRandom r = ThreadLocalRandom.current();

        FishType fallback = catalogue.values().stream().findFirst().orElseThrow();

        if (eligible.isEmpty()) {
            return fallback;
        }

        double luckLevels = rod.getEnchantmentLevel(Enchantment.LUCK_OF_THE_SEA);
        double luckScalar = Math.min(4.5, luckLevels * 0.35 + (baitOpt == null ? 0 : baitOpt.luckBonusFlat()));

        LinkedHashMap<FishType, Double> weights = new LinkedHashMap<>();
        double sum = 0;
        for (FishType ft : eligible) {
            double w = ft.baseWeight() * rarityMultiplier(ft.rarityLabel(), baitOpt);
            double bias = ft.rarityTierScore() > 2 ? luckScalar : 0;
            w *= Math.max(0.05, 1 + bias + (luckScalar * 0.08 * ft.rarityTierScore()));
            weights.put(ft, w);
            sum += w;
        }

        double pick = r.nextDouble(sum);
        for (Map.Entry<FishType, Double> e : weights.entrySet()) {
            pick -= e.getValue();
            if (pick <= 0) {
                return e.getKey();
            }
        }
        return eligible.get(eligible.size() - 1);
    }

    private static double rarityMultiplier(String rarity, BaitVariant bait) {
        if (bait == null || bait.rarityWeightOffsets().isEmpty()) {
            return 1;
        }
        Double v = bait.rarityWeightOffsets().get(rarity.toUpperCase(Locale.ROOT));
        if (v == null) return 1;
        return Math.max(0.05, v);
    }
}
