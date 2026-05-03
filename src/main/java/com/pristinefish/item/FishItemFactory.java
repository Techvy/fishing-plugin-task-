package com.pristinefish.item;

import com.pristinefish.bait.BaitVariant;
import com.pristinefish.fishing.FishType;
import com.pristinefish.message.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public final class FishItemFactory {

    private final JavaPlugin plugin;
    private final Msg msg;
    private final PdcKeys keys;
    private final MiniMessage mini = MiniMessage.miniMessage();

    public FishItemFactory(JavaPlugin plugin, Msg msg, PdcKeys keys) {
        this.plugin = plugin;
        this.msg = msg;
        this.keys = keys;
    }

    public Component displayComponent(FishType type) {
        return decorateName(mini.deserialize(type.displayMini()));
    }

    public ItemStack fishStack(FishType type, double massKg, double lengthCm) {
        ItemStack stack = new ItemStack(type.material());
        double roundedKg = Math.round(massKg * 100d) / 100d;
        double roundedCm = Math.round(lengthCm * 10d) / 10d;

        List<String> tmpl = msg.miniLines("item-lore");
        List<Component> lore = new ArrayList<>();
        for (String line : tmpl) {
            String replaced = line
                    .replace("{weight}", Double.toString(roundedKg))
                    .replace("{length}", Double.toString(roundedCm))
                    .replace("{rarity}", type.rarityLabel());
            lore.add(decorateLoreLine(mini.deserialize(replaced)));
        }

        ItemMeta meta = stack.getItemMeta();
        meta.displayName(displayComponent(type));
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);

        meta.getPersistentDataContainer().set(keys.fishSpecies(), PersistentDataType.STRING, type.id());
        meta.getPersistentDataContainer().set(keys.fishKg(), PersistentDataType.DOUBLE, massKg);
        meta.getPersistentDataContainer().set(keys.fishCm(), PersistentDataType.DOUBLE, lengthCm);
        meta.getPersistentDataContainer().set(keys.fishRarityLabel(), PersistentDataType.STRING, type.rarityLabel());

        if (type.customModelData() != 0) {
            meta.setCustomModelData(type.customModelData());
        }

        stack.setItemMeta(meta);
        return stack;
    }

    public ItemStack baitStack(BaitVariant variant, int stackSize) {
        ItemStack bait = new ItemStack(variant.material(), Math.min(64, Math.max(1, stackSize)));
        ItemMeta meta = bait.getItemMeta();
        meta.displayName(decorateName(mini.deserialize(variant.displayMini())));
        if (!variant.loreMini().isEmpty()) {
            List<Component> lore = variant.loreMini().stream().map(s -> decorateLoreLine(mini.deserialize(s))).toList();
            meta.lore(lore);
        }
        if (variant.customModelData() != 0) {
            meta.setCustomModelData(variant.customModelData());
        }
        meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);

        meta.getPersistentDataContainer().set(keys.baitId(), PersistentDataType.STRING, variant.id());
        meta.getPersistentDataContainer().set(keys.taggedBaitMarker(), PersistentDataType.BYTE, (byte) 1);

        bait.setItemMeta(meta);
        return bait;
    }

    /** True when this stack intentionally matches a bait entry (explicit NBT tagging). */
    public boolean knowsBaitId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return stack.getItemMeta().getPersistentDataContainer().has(keys.taggedBaitMarker());
    }

    public String baitId(ItemStack stack) {
        if (stack == null || stack.getItemMeta() == null) return null;
        return stack.getItemMeta().getPersistentDataContainer().get(keys.baitId(), PersistentDataType.STRING);
    }

    public boolean attachBait(ItemStack rod, BaitVariant variant, int totalUsesLeft) {
        if (rod == null || rod.getType() != Material.FISHING_ROD || !rod.hasItemMeta()) return false;
        ItemMeta meta = rod.getItemMeta();
        meta.getPersistentDataContainer().set(keys.baitId(), PersistentDataType.STRING, variant.id());
        meta.getPersistentDataContainer().set(keys.baitUses(), PersistentDataType.INTEGER, totalUsesLeft);
        rod.setItemMeta(meta);
        return true;
    }

    public void decrementOrClearBait(ItemStack rod) {
        if (rod == null || rod.getType() != Material.FISHING_ROD || !rod.hasItemMeta()) return;
        ItemMeta meta = rod.getItemMeta();
        Integer left = meta.getPersistentDataContainer().get(keys.baitUses(), PersistentDataType.INTEGER);
        if (left == null || left <= 1) {
            meta.getPersistentDataContainer().remove(keys.baitId());
            meta.getPersistentDataContainer().remove(keys.baitUses());
        } else {
            meta.getPersistentDataContainer().set(keys.baitUses(), PersistentDataType.INTEGER, left - 1);
        }
        rod.setItemMeta(meta);
    }

    public BaitVariant activeBait(ItemStack rod, java.util.Map<String, BaitVariant> defs) {
        if (rod == null || rod.getType() != Material.FISHING_ROD || !rod.hasItemMeta()) return null;
        ItemMeta meta = rod.getItemMeta();
        String id = meta.getPersistentDataContainer().get(keys.baitId(), PersistentDataType.STRING);
        if (id == null) return null;
        return defs.get(id);
    }

    public Integer baitUses(ItemStack rod) {
        if (rod == null || !rod.hasItemMeta()) return null;
        return rod.getItemMeta().getPersistentDataContainer().get(keys.baitUses(), PersistentDataType.INTEGER);
    }

    public void clearRodBait(ItemStack rod) {
        if (rod == null || !rod.hasItemMeta()) return;
        ItemMeta meta = rod.getItemMeta();
        meta.getPersistentDataContainer().remove(keys.baitId());
        meta.getPersistentDataContainer().remove(keys.baitUses());
        rod.setItemMeta(meta);
    }

    private static Component decorateName(Component base) {
        return base.decoration(TextDecoration.ITALIC, false);
    }

    private static Component decorateLoreLine(Component line) {
        return line.decoration(TextDecoration.ITALIC, false);
    }

}
