package com.pristinefish.listener;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class FishingRodUtil {

    private FishingRodUtil() {
    }

    public static ItemStack activeRod(Player player) {
        ItemStack mh = player.getInventory().getItemInMainHand();
        if (mh.getType() == Material.FISHING_ROD) {
            return mh;
        }
        ItemStack oh = player.getInventory().getItemInOffHand();
        return oh.getType() == Material.FISHING_ROD ? oh : null;
    }

    /** Best-effort rod hotbar placement from {@link org.bukkit.event.player.PlayerFishEvent} hand hints. */
    public static ItemStack rodForFishEvent(Player player, org.bukkit.inventory.EquipmentSlot hand) {
        if (hand != null) {
            ItemStack s = player.getInventory().getItem(hand);
            if (s.getType() == Material.FISHING_ROD) {
                return s;
            }
        }
        ItemStack guessed = activeRod(player);
        if (guessed != null) return guessed;
        return player.getInventory().getItemInMainHand().getType() == Material.FISHING_ROD
                ? player.getInventory().getItemInMainHand()
                : player.getInventory().getItemInOffHand();
    }
}
