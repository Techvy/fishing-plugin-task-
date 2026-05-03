package com.pristinefish.listener;

import com.pristinefish.PristineFishPlugin;
import com.pristinefish.bait.BaitVariant;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Applies bait pacing multipliers whenever a bobber is cast.
 */
public final class ProjectileBobberTuneListener implements Listener {

    private final PristineFishPlugin plugin;

    public ProjectileBobberTuneListener(PristineFishPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile instanceof FishHook hook)) return;
        if (!(hook.getShooter() instanceof Player player)) return;
        ItemStack rod = FishingRodUtil.activeRod(player);
        if (rod == null || rod.getType() != org.bukkit.Material.FISHING_ROD) return;
        BaitVariant bait = plugin.factory().activeBait(rod, plugin.baits());
        if (bait == null) return;

        double floor = plugin.configuration().baitMinCatchFactor();
        double speed = Math.max(floor, Math.min(bait.catchSpeedMultiplier(), 1));

        hook.setWaitTime(
                tighten(hook.getMinWaitTime(), speed),
                tighten(hook.getMaxWaitTime(), speed)
        );
        hook.setLureTime(
                tighten(hook.getMinLureTime(), speed),
                tighten(hook.getMaxLureTime(), speed)
        );
    }

    private static int tighten(int ticks, double factor) {
        int scaled = (int) Math.round(ticks * factor);
        return Math.max(20, scaled);
    }
}
