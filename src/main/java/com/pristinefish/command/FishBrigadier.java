package com.pristinefish.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.pristinefish.PristineFishPlugin;
import com.pristinefish.fishing.FishType;
import com.pristinefish.gui.FishGuiCoordinator;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static com.mojang.brigadier.Command.SINGLE_SUCCESS;

public final class FishBrigadier {

    private FishBrigadier() {
    }

    public static void register(PristineFishPlugin plugin, Commands commands) {
        LiteralCommandNode<CommandSourceStack> root = Commands.literal("fish")
                .executes(ctx -> {
                    Audience aud = Audience.audience(ctx.getSource().getSender());
                    aud.sendMessage(Component.text("/fish history — personal catches", NamedTextColor.AQUA));
                    aud.sendMessage(Component.text("/fish reload — admin reload", NamedTextColor.GOLD));
                    aud.sendMessage(Component.text("/fish get <id> [amount] — admin grant", NamedTextColor.GREEN));
                    aud.sendMessage(Component.text("/fish index — admin species GUI", NamedTextColor.LIGHT_PURPLE));
                    return SINGLE_SUCCESS;
                })
                .then(reloadNode(plugin))
                .then(historyNode(plugin))
                .then(getNode(plugin))
                .then(indexNode(plugin))
                .build();
        commands.register(
                root,
                "<gradient:#6bcaff:#9efbff>PristineFish</gradient> tooling",
                List.of("pfish"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> reloadNode(PristineFishPlugin plugin) {
        return Commands.literal("reload")
                .requires(src -> src.getSender().hasPermission("pristinefish.admin"))
                .executes(ctx -> {
                    Audience aud = Audience.audience(ctx.getSource().getSender());
                    if (plugin.reloadPluginState()) {
                        aud.sendMessage(plugin.msg().component("reload-done", null));
                    } else {
                        aud.sendMessage(plugin.msg().component("reload-database-fallback", null));
                    }
                    return SINGLE_SUCCESS;
                });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> historyNode(PristineFishPlugin plugin) {
        return Commands.literal("history")
                .requires(src -> src.getSender().hasPermission("pristinefish.history"))
                .requires(src -> src.getExecutor() instanceof Player)
                .executes(ctx -> {
                    FishGuiCoordinator.openOwnHistory(plugin, (Player) ctx.getSource().getExecutor(), 0);
                    return SINGLE_SUCCESS;
                });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> indexNode(PristineFishPlugin plugin) {
        return Commands.literal("index")
                .requires(src -> src.getSender().hasPermission("pristinefish.admin"))
                .requires(src -> src.getExecutor() instanceof Player)
                .executes(ctx -> {
                    FishGuiCoordinator.openAdminIndex(plugin, (Player) ctx.getSource().getExecutor(), 0);
                    return SINGLE_SUCCESS;
                });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> getNode(PristineFishPlugin plugin) {
        return Commands.literal("get")
                .requires(src -> src.getSender().hasPermission("pristinefish.admin"))
                .requires(src -> src.getExecutor() instanceof Player)
                .then(Commands.argument("species", StringArgumentType.word())
                        .suggests((ctx, builder) -> speciesSuggestions(plugin, builder))
                        .executes(ctx -> giveFish(plugin, ctx, 1))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 576))
                                .executes(ctx -> giveFish(plugin, ctx, IntegerArgumentType.getInteger(ctx, "count")))));
    }

    private static CompletableFuture<Suggestions> speciesSuggestions(PristineFishPlugin plugin, SuggestionsBuilder builder) {
        String token = builder.getRemaining().toLowerCase();
        for (String id : plugin.fishCatalogue().keySet()) {
            if (id.toLowerCase().startsWith(token)) {
                builder.suggest(id);
            }
        }
        return builder.buildFuture();
    }

    private static int giveFish(PristineFishPlugin plugin, CommandContext<CommandSourceStack> ctx, int count) {
        String id = StringArgumentType.getString(ctx, "species");
        FishType type = plugin.fishCatalogue().get(id);
        Audience aud = Audience.audience(ctx.getSource().getSender());
        if (type == null) {
            Map<String, String> map = Map.of("fish", id);
            aud.sendMessage(plugin.msg().component("unknown-fish", map));
            return SINGLE_SUCCESS;
        }
        Player player = (Player) ctx.getSource().getExecutor();
        java.util.concurrent.ThreadLocalRandom rnd = java.util.concurrent.ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            double mass = type.rollMassKg(rnd);
            double length = type.rollLengthCm(rnd);
            ItemStack crafted = plugin.factory().fishStack(type, mass, length);
            HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(crafted);
            overflow.values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left.clone()));
        }
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("count", Integer.toString(count));
        placeholders.put("fish", miniStrip(type.displayMini()));
        aud.sendMessage(plugin.msg().component("given-fish", placeholders));
        return SINGLE_SUCCESS;
    }

    /** Strip MiniMessage-ish angle brackets lightly for placeholders. */
    private static String miniStrip(String miniFragment) {
        return miniFragment.replaceAll("<[^>]+>", "").trim();
    }
}
