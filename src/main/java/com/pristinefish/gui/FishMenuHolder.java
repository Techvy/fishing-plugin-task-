package com.pristinefish.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

public final class FishMenuHolder implements InventoryHolder {

    public enum Kind {
        HISTORY,
        INDEX
    }

    private Inventory inventory;
    private final Kind kind;
    private final UUID viewer;
    private int page;

    public FishMenuHolder(Kind kind, UUID viewer, int page) {
        this.kind = kind;
        this.viewer = viewer;
        this.page = page;
    }

    /** Must be called immediately after {@link org.bukkit.Bukkit#createInventory(InventoryHolder, int, net.kyori.adventure.text.Component)}. */
    public void bind(Inventory created) {
        this.inventory = created;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public Kind kind() {
        return kind;
    }

    public UUID viewer() {
        return viewer;
    }

    public int page() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }
}
