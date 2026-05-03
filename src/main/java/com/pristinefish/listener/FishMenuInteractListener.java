package com.pristinefish.listener;

import com.pristinefish.PristineFishPlugin;
import com.pristinefish.gui.FishGuiCoordinator;
import com.pristinefish.gui.FishMenuHolder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

/** Locks custom fish menus while wiring pagination controls. */
public final class FishMenuInteractListener implements Listener {

    private final PristineFishPlugin plugin;

    public FishMenuInteractListener(PristineFishPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder() instanceof FishMenuHolder)) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof FishMenuHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!player.getUniqueId().equals(holder.viewer())) {
            event.setCancelled(true);
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() != top) {
            return;
        }

        int slot = event.getRawSlot();
        if (!(slot == 45 || slot == 49 || slot == 53)) {
            return;
        }

        if (slot == 49) {
            player.closeInventory();
            return;
        }

        Material type = event.getCurrentItem() == null ? Material.AIR : event.getCurrentItem().getType();
        if (type != Material.ARROW) {
            return;
        }

        if (holder.kind() == FishMenuHolder.Kind.HISTORY) {
            if (slot == 45) {
                FishGuiCoordinator.openOwnHistory(plugin, player, Math.max(0, holder.page() - 1));
            } else if (slot == 53) {
                FishGuiCoordinator.openOwnHistory(plugin, player, holder.page() + 1);
            }
        } else {
            if (slot == 45) {
                FishGuiCoordinator.openAdminIndex(plugin, player, Math.max(0, holder.page() - 1));
            } else if (slot == 53) {
                FishGuiCoordinator.openAdminIndex(plugin, player, holder.page() + 1);
            }
        }
    }
}
