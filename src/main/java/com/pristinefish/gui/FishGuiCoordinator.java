package com.pristinefish.gui;

import com.pristinefish.PristineFishPlugin;
import com.pristinefish.fishing.FishType;
import com.pristinefish.model.StoredCatch;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class FishGuiCoordinator {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private FishGuiCoordinator() {
    }

    public static void openOwnHistory(PristineFishPlugin plugin, Player player, int page) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                int perPage = 45;
                int total = plugin.database().count(player.getUniqueId());
                int pages = Math.max(1, (int) Math.ceil(total / (double) perPage));
                int safePage = Math.max(0, Math.min(page, pages - 1));
                List<StoredCatch> rowsData = plugin.database().fetchPage(player.getUniqueId(), safePage * perPage, perPage);
                List<StoredCatch> copy = new ArrayList<>(rowsData);
                int finalPage = safePage;
                Bukkit.getScheduler().runTask(plugin, () -> paintHistory(plugin, player, finalPage, pages, copy, total));
            } catch (Exception e) {
                plugin.getLogger().warning("Failed fetching history: " + e.getMessage());
                Bukkit.getScheduler().runTask(plugin,
                        () -> player.sendMessage(Component.text("History query failed — see console.", NamedTextColor.RED)));
            }
        });
    }

    private static void paintHistory(PristineFishPlugin plugin, Player player, int page, int pages, List<StoredCatch> catches, int total) {
        String titleMini = plugin.configuration().gui().historyTitle();
        Component title = MINI.deserialize(titleMini).decoration(TextDecoration.ITALIC, false);

        FishMenuHolder holder = new FishMenuHolder(FishMenuHolder.Kind.HISTORY, player.getUniqueId(), page);
        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.bind(inv);

        Map<String, FishType> cat = plugin.fishCatalogue();
        int slot = 0;
        for (StoredCatch sc : catches) {
            FishType def = cat.get(sc.fishId());
            Material icon = def == null ? Material.COD : def.material();
            ItemStack item = new ItemStack(icon);
            item.editMeta(meta -> {
                Component name = def == null
                        ? Component.text(sc.fishId(), NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false)
                        : MINI.deserialize(def.displayMini()).decoration(TextDecoration.ITALIC, false);
                meta.displayName(name);
                String whenStr = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                        .withZone(ZoneId.systemDefault())
                        .format(sc.caughtAt());
                List<Component> lore = List.of(
                        Component.text("Species: " + sc.fishId(), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                        Component.text(String.format(java.util.Locale.ROOT, "Mass: %.2f kg • Length: %.1f cm", sc.weightKg(), sc.lengthCm()), NamedTextColor.WHITE)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.text("Rarity: " + sc.rarity(), NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false),
                        Component.text("When: " + whenStr, NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false),
                        Component.text("Biome: " + Objects.toString(sc.biomeKey(), "—"), NamedTextColor.DARK_AQUA)
                                .decoration(TextDecoration.ITALIC, false)
                );
                meta.lore(lore);
                if (def != null && def.customModelData() != 0) {
                    meta.setCustomModelData(def.customModelData());
                }
            });
            inv.setItem(slot++, item);
        }

        ItemStack filler = pane(Material.LIGHT_GRAY_STAINED_GLASS_PANE, " ");
        while (slot < 45) {
            inv.setItem(slot++, filler);
        }

        boolean hasPrev = page > 0;
        boolean hasNext = page < pages - 1;
        inv.setItem(45, navButton(Material.ARROW, Component.text("Previous", NamedTextColor.YELLOW), hasPrev));
        inv.setItem(49, navButton(Material.BARRIER, Component.text("Close", NamedTextColor.RED), true));
        inv.setItem(53, navButton(Material.ARROW, Component.text("Next", NamedTextColor.YELLOW), hasNext));

        player.openInventory(inv);
        if (catches.isEmpty()) {
            player.sendMessage(plugin.msg().component("history-empty", null));
        }
        player.sendMessage(Component.text(
                "Showing page " + (page + 1) + "/" + pages + " • " + total + " total catches",
                NamedTextColor.DARK_GRAY));
    }

    public static void openAdminIndex(PristineFishPlugin plugin, Player player, int page) {
        List<FishType> ordered = FishType.sortedByRarityThenId(plugin.fishCatalogue());
        int perPage = 45;
        int pages = Math.max(1, (int) Math.ceil(ordered.size() / (double) perPage));
        int safePage = Math.max(0, Math.min(page, pages - 1));
        String titleMini = plugin.configuration().gui().indexTitle();
        Component title = MINI.deserialize(titleMini).decoration(TextDecoration.ITALIC, false);

        FishMenuHolder holder = new FishMenuHolder(FishMenuHolder.Kind.INDEX, player.getUniqueId(), safePage);
        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.bind(inv);

        int start = safePage * perPage;
        int slot = 0;
        for (int i = start; i < ordered.size() && slot < 45; i++) {
            FishType ft = ordered.get(i);
            ItemStack show = plugin.factory().fishStack(
                    ft,
                    Math.round((ft.kgMin() + ft.kgMax()) * 50d) / 100d,
                    Math.round((ft.cmMin() + ft.cmMax()) * 50d) / 100d);
            inv.setItem(slot++, sampleToken(show, ft));
        }

        ItemStack filler = pane(Material.LIGHT_GRAY_STAINED_GLASS_PANE, " ");
        while (slot < 45) {
            inv.setItem(slot++, filler);
        }

        inv.setItem(45, navButton(Material.ARROW, Component.text("Previous", NamedTextColor.YELLOW), safePage > 0));
        inv.setItem(49, navButton(Material.BARRIER, Component.text("Close", NamedTextColor.RED), true));
        inv.setItem(53, navButton(Material.ARROW, Component.text("Next", NamedTextColor.YELLOW), safePage < pages - 1));

        player.openInventory(inv);
        player.sendMessage(Component.text(
                "Species index page " + (safePage + 1) + "/" + pages + " (" + ordered.size() + " types)",
                NamedTextColor.DARK_GRAY));
    }

    /** Strip PDC payloads so the lore reads as specimen labels only. */
    private static ItemStack sampleToken(ItemStack base, FishType ft) {
        ItemStack dup = base.clone();
        dup.editMeta(ItemMeta.class, meta -> {
            for (NamespacedKey key : meta.getPersistentDataContainer().getKeys()) {
                meta.getPersistentDataContainer().remove(key);
            }
            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("Key: " + ft.id(), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text("Rarity tier score: " + ft.rarityTierScore(), NamedTextColor.DARK_PURPLE)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text("Base pool weight " + ft.baseWeight(), NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            meta.lore(lore);
        });
        return dup;
    }

    private static ItemStack pane(Material mat, String name) {
        ItemStack s = new ItemStack(mat);
        s.editMeta(meta -> meta.displayName(Component.text(name)));
        return s;
    }

    private static ItemStack navButton(Material mat, Component name, boolean enabled) {
        ItemStack s = new ItemStack(enabled ? mat : Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = s.getItemMeta();
        meta.displayName(name);
        s.setItemMeta(meta);
        return s;
    }
}
