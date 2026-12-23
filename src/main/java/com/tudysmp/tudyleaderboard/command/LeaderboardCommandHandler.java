package com.tudysmp.tudyleaderboard.command;

import com.tudysmp.tudyleaderboard.TudyLeaderboardPlugin;
import com.tudysmp.tudyleaderboard.gui.LeaderboardGuiService;
import com.tudysmp.tudyleaderboard.model.LeaderboardCategory;
import com.tudysmp.tudyleaderboard.service.MessageService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class LeaderboardCommandHandler implements TabExecutor {

    private final TudyLeaderboardPlugin plugin;
    private final LeaderboardGuiService guiService;
    private final MessageService messageService;

    public LeaderboardCommandHandler(
            TudyLeaderboardPlugin plugin,
            LeaderboardGuiService guiService,
            MessageService messageService
    ) {
        this.plugin = plugin;
        this.guiService = guiService;
        this.messageService = messageService;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if ("tudyleaderboard".equalsIgnoreCase(command.getName())) {
            if (!sender.hasPermission("tudyleaderboard.admin")) {
                messageService.send(sender, "no-permission");
                return true;
            }
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                plugin.reloadPluginConfigs();
                messageService.send(sender, "reloaded");
                return true;
            }
            sender.sendMessage(messageService.parse("<aqua>Kullanım: <white>/tudyleaderboard reload</white></aqua>"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            messageService.send(sender, "only-players");
            return true;
        }

        if ("baltop".equalsIgnoreCase(command.getName())) {
            guiService.openLeaderboard(player, LeaderboardCategory.MONEY, 0);
            return true;
        }

        LeaderboardCategory category = args.length >= 1
                ? LeaderboardCategory.fromArg(args[0])
                : LeaderboardCategory.KILLS;

        guiService.openLeaderboard(player, category, 0);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if ("tudyleaderboard".equalsIgnoreCase(command.getName())) {
            if (args.length == 1 && sender.hasPermission("tudyleaderboard.admin")) {
                return "reload".startsWith(args[0].toLowerCase(Locale.ROOT)) ? List.of("reload") : List.of();
            }
            return List.of();
        }

        if (args.length == 1) {
            String lower = args[0].toLowerCase(Locale.ROOT);
            List<String> cats = new ArrayList<>();
            for (LeaderboardCategory cat : LeaderboardCategory.values()) {
                if (cat.id().startsWith(lower)) {
                    cats.add(cat.id());
                }
            }
            return cats;
        }
        return List.of();
    }
}
