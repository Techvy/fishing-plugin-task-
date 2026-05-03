package com.pristinefish.message;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** MiniMessage façade with prefix interpolation helpers. */
public final class Msg {

    private final JavaPlugin plugin;
    private final MiniMessage mini = MiniMessage.miniMessage();

    private YamlConfiguration bundled;
    private String prefixMm = "";

    public Msg(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload(YamlConfiguration bundledCopy) {
        this.bundled = bundledCopy;
        this.prefixMm = bundled.getString("prefix", "<gray>[PF]</gray> ");
    }

    public Component component(String yamlKey, Map<String, String> placeholders) {
        if (bundled == null) {
            throw new IllegalStateException("Messages not loaded yet.");
        }
        String rawLine = bundled.getString(yamlKey, "<red>Missing message:</red> <white>" + yamlKey + "</white>");
        if (placeholders != null) {
            for (Map.Entry<String, String> e : placeholders.entrySet()) {
                rawLine = rawLine.replace("<" + e.getKey() + ">", e.getValue());
                rawLine = rawLine.replace("{" + e.getKey() + "}", e.getValue());
            }
        }
        rawLine = rawLine.replace("<prefix>", prefixMm);
        return mini.deserialize(rawLine);
    }

    public void send(CommandSender viewer, String yamlKey, Map<String, String> placeholders) {
        viewer.sendMessage(component(yamlKey, placeholders));
    }

    /** Ordered MiniMessage snippets for lore lines etc. */
    public List<String> miniLines(String listKey) {
        if (bundled == null) {
            return List.of();
        }
        List<?> rawList = bundled.getList(listKey, List.of());
        List<String> out = new ArrayList<>();
        for (Object o : rawList) {
            if (o != null) {
                out.add(String.valueOf(o).replace("<prefix>", prefixMm));
            }
        }
        return out;
    }

    public static YamlConfiguration bundledOrDisk(JavaPlugin plugin, String filename) throws IOException {
        File file = new File(plugin.getDataFolder(), filename);
        if (!plugin.getDataFolder().exists()) {
            //noinspection ResultOfMethodCallIgnored
            plugin.getDataFolder().mkdirs();
        }
        // Copy default from jar if absent
        if (!file.exists()) {
            InputStream embedded = plugin.getResource(filename.startsWith("/") ? filename.substring(1) : filename);
            if (embedded == null && !filename.endsWith(".yml")) {
                embedded = plugin.getResource(filename + ".yml");
            }
            if (embedded != null) {
                Files.copy(embedded, file.toPath());
            } else {
                Files.writeString(file.toPath(), "prefix: '<gray>[PF]</gray> '\n");
            }
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    /** Plain-ish text extraction for inventories that still want simple strings rarely. */
    public String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    /** Convert MiniMessage YAML string directly (already replaced prefix placeholders). */
    public Component deserializeRaw(String yamlFragment) {
        return mini.deserialize(yamlFragment.replace("<prefix>", prefixMm));
    }
}
