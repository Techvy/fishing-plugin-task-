package com.pristinefish.listener;

import com.pristinefish.PristineFishPlugin;
import com.pristinefish.bait.BaitVariant;
import com.pristinefish.fishing.FishingContext;
import com.pristinefish.fishing.FishRoller;
import com.pristinefish.fishing.FishType;
import com.pristinefish.fishing.WorldWeather;
import io.papermc.paper.world.MoonPhase;
import org.bukkit.block.Biome;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.sql.SQLException;
import java.time.Instant;

/**
 * Replaces curated vanilla catches with customised species while maintaining junk/treasure drops untouched.
 */
public final class CustomFishRewardListener implements Listener {

    private final PristineFishPlugin plugin;

    public CustomFishRewardListener(PristineFishPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;

        Entity entity = event.getCaught();
        if (!(entity instanceof Item itemEntity)) return;

        Player player = event.getPlayer();
        ItemStack loot = itemEntity.getItemStack();
        if (!plugin.configuration().materialsToReplace().contains(loot.getType())) return;

        EquipmentSlot hinted = event.getHand();
        ItemStack rod = FishingRodUtil.rodForFishEvent(player, hinted);
        if (rod == null || rod.getType() != org.bukkit.Material.FISHING_ROD) {
            rod = FishingRodUtil.activeRod(player);
        }
        BaitVariant bait = rod != null ? plugin.factory().activeBait(rod, plugin.baits()) : null;

        FishingContext ctx = contextFrom(player);
        FishType rolled = FishRoller.rollFish(plugin.fishCatalogue(), ctx, rod == null ? new ItemStack(org.bukkit.Material.FISHING_ROD) : rod, bait);

        var rng = java.util.concurrent.ThreadLocalRandom.current();
        double massKg = rolled.rollMassKg(rng);
        double lengthCm = rolled.rollLengthCm(rng);

        ItemStack customised = plugin.factory().fishStack(rolled, massKg, lengthCm);
        itemEntity.setItemStack(customised);

        if (rod != null && bait != null) {
            plugin.factory().decrementOrClearBait(rod);
        }

        Instant when = Instant.now();
        Biome biome = ctx.biome();

        plugin.async(() -> {
            try {
                if (!plugin.database().alive()) return;
                plugin.database().insert(
                        player.getUniqueId(),
                        rolled.id(),
                        rolled.rarityLabel(),
                        massKg,
                        lengthCm,
                        biome == null ? null : biome.getKey().toString(),
                        ctx.world().getName(),
                        when);
            } catch (SQLException sql) {
                plugin.getLogger().warning("Persisting fish catch failed: " + sql.getMessage());
            }
        });
    }

    private FishingContext contextFrom(Player player) {
        var loc = player.getLocation();
        var world = loc.getWorld();
        Biome biome = loc.getBlock().getBiome();
        MoonPhase moon = MoonPhase.getPhase(loc.getWorld().getFullTime() / 24000L);
        return new FishingContext(
                player,
                world,
                biome,
                WorldWeather.fromWorld(world),
                world.getTime(),
                loc.getBlockY(),
                moon.ordinal());
    }

}
