package com.pristinefish.listener;

import com.pristinefish.PristineFishPlugin;
import com.pristinefish.bait.BaitVariant;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Drag-stack interaction — seat baits by dropping lure stacks atop fishing rods in any benign inventory GUI.
 */
public final class FishInventoryBaitApplicator implements Listener {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private final PristineFishPlugin plugin;

    public FishInventoryBaitApplicator(PristineFishPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        InventoryType topType = event.getView().getTopInventory().getType();
        if (topType == InventoryType.WORKBENCH || topType == InventoryType.ENCHANTING) {
            return;
        }

        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (player.getGameMode() == GameMode.SPECTATOR) return;

        ItemStack clicked = event.getCurrentItem();
        ItemStack cursor = event.getCursor();
        if (!isRodStack(clicked) || cursor == null || cursor.getType().isAir()) return;

        BaitVariant lure = resolveBaitVariant(cursor);
        if (lure == null) return;

        ItemStack simulatedRod = clicked.clone();
        if (!plugin.factory().attachBait(simulatedRod, lure, lure.uses())) {
            return;
        }

        boolean creative = player.getGameMode() == GameMode.CREATIVE;

        event.setCancelled(true);

        ItemStack baitLeft = cursor.clone();
        if (!creative) {
            int nextAmount = baitLeft.getAmount() - 1;
            baitLeft.setAmount(Math.max(nextAmount, 0));
        }

        event.setCurrentItem(simulatedRod);
        if (!creative && baitLeft.getAmount() <= 0) {
            event.setCursor(new ItemStack(Material.AIR));
        } else {
            event.setCursor(creative ? cursor : baitLeft);
        }

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("uses", Integer.toString(lure.uses()));
        placeholders.put("name", plainName(lure));
        Audience.audience(player).sendActionBar(plugin.msg().component("fish-attached-actionbar", placeholders));
        Audience.audience(player).sendMessage(plugin.msg().component("fish-attached-chat", placeholders));
    }

    private String plainName(BaitVariant lure) {
        return plugin.msg().plain(MINI.deserialize(lure.displayMini()));
    }

    private boolean isRodStack(ItemStack stack) {
        return stack != null && stack.getType() == Material.FISHING_ROD;
    }

    private BaitVariant resolveBaitVariant(ItemStack lureStack) {
        if (plugin.factory().knowsBaitId(lureStack)) {
            String baitId = plugin.factory().baitId(lureStack);
            if (baitId == null) return null;
            return plugin.baits().get(baitId);
        }

        Integer cmd = loreStackCMD(lureStack);
        List<BaitVariant> guess = BaitVariant.guessFromStack(plugin.baits(), lureStack.getType(), cmd);
        return guess.size() == 1 ? guess.get(0) : null;
    }

    private Integer loreStackCMD(ItemStack stack) {
        if (!stack.hasItemMeta() || !stack.getItemMeta().hasCustomModelData()) return null;
        return stack.getItemMeta().getCustomModelData();
    }
}
