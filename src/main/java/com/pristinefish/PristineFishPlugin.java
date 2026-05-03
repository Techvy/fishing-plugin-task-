package com.pristinefish;

import com.pristinefish.bait.BaitVariant;
import com.pristinefish.command.FishBrigadier;
import com.pristinefish.config.PristineConfig;
import com.pristinefish.database.CatchDatabase;
import com.pristinefish.fishing.FishType;
import com.pristinefish.item.FishItemFactory;
import com.pristinefish.item.PdcKeys;
import com.pristinefish.listener.CustomFishRewardListener;
import com.pristinefish.listener.FishInventoryBaitApplicator;
import com.pristinefish.listener.FishMenuInteractListener;
import com.pristinefish.listener.ProjectileBobberTuneListener;
import com.pristinefish.message.Msg;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PristineFishPlugin extends JavaPlugin {

    private volatile PristineConfig configuration;
    private volatile Msg messaging;
    private final CatchDatabase database = new CatchDatabase(this);
    private final Map<String, FishType> fishTypes = new LinkedHashMap<>();
    private final Map<String, BaitVariant> baitVariants = new LinkedHashMap<>();
    private volatile FishItemFactory fishItemFactory;
    private volatile PdcKeys keys;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        writeStarterAssets();
        this.keys = PdcKeys.plugin(this);
        if (!reloadPluginState()) {
            getLogger().severe("Aborting startup: database unavailable.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        var pm = getServer().getPluginManager();
        pm.registerEvents(new CustomFishRewardListener(this), this);
        pm.registerEvents(new ProjectileBobberTuneListener(this), this);
        pm.registerEvents(new FishInventoryBaitApplicator(this), this);
        pm.registerEvents(new FishMenuInteractListener(this), this);

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                FishBrigadier.register(this, event.registrar()));

        getLogger().info("PristineFish hooked into lifecycle & listeners.");
    }

    @Override
    public void onDisable() {
        database.close();
    }

    public boolean reloadPluginState() {
        reloadConfig();
        try {
            PristineConfig cfg = PristineConfig.fromYaml(getConfig(), this);
            this.configuration = cfg;

            File msgFile = new File(getDataFolder(), cfg.messagesFile());
            YamlConfiguration msgs = YamlConfiguration.loadConfiguration(msgFile);
            Msg msgService = new Msg(this);
            msgService.reload(msgs);
            this.messaging = msgService;
            this.fishItemFactory = new FishItemFactory(this, messaging, keys);

            Map<String, FishType> fishes = mergeFishDefinitions(cfg.fishTypeFiles());
            synchronized (fishTypes) {
                fishTypes.clear();
                fishTypes.putAll(fishes);
            }

            Map<String, BaitVariant> baits = mergeBaitDefinitions(cfg.baitFiles());
            synchronized (baitVariants) {
                baitVariants.clear();
                baitVariants.putAll(baits);
            }

            database.reopen(cfg.storage(), getDataFolder());
            return database.alive();
        } catch (IllegalArgumentException ex) {
            getLogger().severe("Configuration unacceptable: " + ex.getMessage());
            return false;
        } catch (SQLException ex) {
            getLogger().severe("Unable to reach database — " + ex.getMessage());
            return false;
        }
    }

    private Map<String, FishType> mergeFishDefinitions(List<String> paths) throws IllegalArgumentException {
        Map<String, FishType> merged = new LinkedHashMap<>();
        for (String name : paths) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new File(getDataFolder(), name));
            Map<String, FishType> chunk = FishType.loadAll(yaml, this);
            for (Map.Entry<String, FishType> entry : chunk.entrySet()) {
                FishType displaced = merged.put(entry.getKey(), entry.getValue());
                if (displaced != null) {
                    getLogger().warning("Duplicate fish definition for '" + entry.getKey() + "' in " + name + " — overriding.");
                }
            }
            if (chunk.isEmpty()) {
                getLogger().warning("No fish entries discovered inside " + name);
            }
        }
        return merged;
    }

    private Map<String, BaitVariant> mergeBaitDefinitions(List<String> paths) {
        Map<String, BaitVariant> merged = new LinkedHashMap<>();
        for (String name : paths) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new File(getDataFolder(), name));
            Map<String, BaitVariant> chunk = BaitVariant.loadAll(yaml, this);
            for (Map.Entry<String, BaitVariant> entry : chunk.entrySet()) {
                BaitVariant displaced = merged.put(entry.getKey(), entry.getValue());
                if (displaced != null) {
                    getLogger().warning("Duplicate bait id '" + entry.getKey() + "' in " + name + " — overriding.");
                }
            }
            if (chunk.isEmpty()) {
                getLogger().warning("No bait variants inside " + name);
            }
        }
        return merged;
    }

    private void writeStarterAssets() {
        for (String asset : List.of("messages.yml", "fish-types.yml", "baits.yml")) {
            File target = new File(getDataFolder(), asset);
            if (!target.exists()) {
                saveResource(asset, false);
            }
        }
    }

    public void async(Runnable job) {
        getServer().getScheduler().runTaskAsynchronously(this, job);
    }

    public Msg msg() {
        return messaging;
    }

    public PristineConfig configuration() {
        return configuration;
    }

    public Map<String, FishType> fishCatalogue() {
        synchronized (fishTypes) {
            return Map.copyOf(fishTypes);
        }
    }

    public Map<String, BaitVariant> baits() {
        synchronized (baitVariants) {
            return Map.copyOf(baitVariants);
        }
    }

    public FishItemFactory factory() {
        return fishItemFactory;
    }

    public CatchDatabase database() {
        return database;
    }
}
