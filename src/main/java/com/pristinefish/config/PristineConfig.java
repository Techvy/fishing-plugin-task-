package com.pristinefish.config;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class PristineConfig {

    public enum StorageKind {
        MYSQL,
        SQLITE
    }

    public record StorageMysql(
            String host,
            int port,
            String database,
            String username,
            String password,
            boolean useSsl,
            String tablePrefix,
            int poolSize
    ) {}

    public record StorageSqlite(
            String jdbcPath,
            String tablePrefix
    ) {}

    public record StorageEnvelope(StorageKind kind, StorageMysql mysql, StorageSqlite sqlite) {}

    public record GuiTexts(String historyTitle, String indexTitle) {}

    private final StorageEnvelope storage;
    private final String messagesFile;
    private final List<String> fishTypeFiles = new ArrayList<>();
    private final List<String> baitFiles = new ArrayList<>();
    private final Set<Material> materialsToReplace = new LinkedHashSet<>();
    private final GuiTexts guiTexts;
    private final double baitMinCatchFactor;
    private final int baitHintIntervalTicks;

    private PristineConfig(
            StorageEnvelope storage,
            String messagesFile,
            List<String> fishTypeFiles,
            List<String> baitFiles,
            Set<Material> materialsToReplace,
            GuiTexts guiTexts,
            double baitMinCatchFactor,
            int baitHintIntervalTicks
    ) {
        this.storage = storage;
        this.messagesFile = messagesFile;
        this.fishTypeFiles.addAll(fishTypeFiles);
        this.baitFiles.addAll(baitFiles);
        this.materialsToReplace.addAll(materialsToReplace);
        this.guiTexts = guiTexts;
        this.baitMinCatchFactor = baitMinCatchFactor;
        this.baitHintIntervalTicks = baitHintIntervalTicks;
    }

    public static PristineConfig fromYaml(FileConfiguration c, JavaPlugin plugin) throws IllegalArgumentException {
        String type = c.getString("storage.type", "sqlite").toLowerCase(Locale.ROOT);
        StorageEnvelope envelope;
        if ("mysql".equals(type)) {
            envelope = new StorageEnvelope(
                    StorageKind.MYSQL,
                    new StorageMysql(
                            c.getString("storage.mysql.host", "localhost"),
                            c.getInt("storage.mysql.port", 3306),
                            c.getString("storage.mysql.database", "pristinefish"),
                            c.getString("storage.mysql.username", "minecraft"),
                            c.getString("storage.mysql.password", ""),
                            c.getBoolean("storage.mysql.use-ssl", false),
                            c.getString("storage.mysql.table-prefix", "pf_"),
                            Math.max(1, c.getInt("storage.mysql.pool-size", 3))
                    ),
                    null
            );
        } else {
            String tpl = c.getString("storage.sqlite.file", "{plugin-folder}/database.sqlite");
            envelope = new StorageEnvelope(
                    StorageKind.SQLITE,
                    null,
                    new StorageSqlite(
                            tpl,
                            c.getString("storage.sqlite.table-prefix", "pf_")
                    )
            );
        }

        List<String> fishes = c.getStringList("registration.fish-type-files");
        if (fishes.isEmpty()) fishes = List.of("fish-types.yml");
        List<String> baitsList = c.getStringList("registration.bait-files");
        if (baitsList.isEmpty()) baitsList = List.of("baits.yml");
        String msgs = c.getString("localization.messages-file", "messages.yml");

        List<String> matNames = c.getStringList("fishing.materials-to-replace");
        Set<Material> mats = new LinkedHashSet<>();
        for (String name : matNames) {
            Material m = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
            if (m == null) {
                plugin.getLogger().warning("Unknown fishing replacement material \"" + name + "\" — skipped.");
                continue;
            }
            mats.add(m);
        }
        GuiTexts gui = new GuiTexts(
                c.getString("gui.history.title-history", "<green>History"),
                c.getString("gui.history.title-index", "<gold>Species")
        );

        double minFactor = clamp(c.getDouble("fishing.bait.min-catch-speed-factor", 0.35), 0.08, 0.98);
        int hintTicks = Math.max(60, c.getInt("fishing.bait.attach-hint-interval-ticks", 240));

        return new PristineConfig(envelope, msgs, fishes, baitsList, mats, gui, minFactor, hintTicks);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.min(hi, Math.max(lo, v));
    }

    public StorageEnvelope storage() {
        return storage;
    }

    public String messagesFile() {
        return messagesFile;
    }

    public List<String> fishTypeFiles() {
        return List.copyOf(fishTypeFiles);
    }

    public List<String> baitFiles() {
        return List.copyOf(baitFiles);
    }

    public Set<Material> materialsToReplace() {
        return Set.copyOf(materialsToReplace);
    }

    public GuiTexts gui() {
        return guiTexts;
    }

    public double baitMinCatchFactor() {
        return baitMinCatchFactor;
    }

    public int baitHintIntervalTicks() {
        return baitHintIntervalTicks;
    }
}
