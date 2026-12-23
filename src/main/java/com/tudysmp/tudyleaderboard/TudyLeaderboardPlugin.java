package com.tudysmp.tudyleaderboard;

import com.tudysmp.tudyleaderboard.command.LeaderboardCommandHandler;
import com.tudysmp.tudyleaderboard.gui.LeaderboardGuiService;
import com.tudysmp.tudyleaderboard.listener.LeaderboardListener;
import com.tudysmp.tudyleaderboard.service.LeaderboardCache;
import com.tudysmp.tudyleaderboard.service.MessageService;
import com.tudysmp.tudyleaderboard.service.SoundService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class TudyLeaderboardPlugin extends JavaPlugin {

    private MessageService messageService;
    private LeaderboardCache cache;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.messageService = new MessageService(this);
        SoundService soundService = new SoundService(this);
        this.cache = new LeaderboardCache(this);
        this.cache.start();

        LeaderboardGuiService guiService = new LeaderboardGuiService(this, cache, messageService, soundService);

        getServer().getPluginManager().registerEvents(
                new LeaderboardListener(this, cache, guiService, messageService, soundService),
                this
        );

        LeaderboardCommandHandler commandHandler = new LeaderboardCommandHandler(this, guiService, messageService);
        for (String cmdName : List.of("leaderboard", "baltop", "tudyleaderboard")) {
            PluginCommand cmd = getCommand(cmdName);
            if (cmd != null) {
                cmd.setExecutor(commandHandler);
                cmd.setTabCompleter(commandHandler);
            }
        }

                new com.tudysmp.tudyleaderboard.util.UpdateChecker(this).checkAsync();
getComponentLogger().info(Component.text("TudyLeaderboard başarıyla yüklendi!", NamedTextColor.AQUA));
    }

    @Override
    public void onDisable() {
        if (cache != null) {
            cache.stop();
        }
    }

    public void reloadPluginConfigs() {
        reloadConfig();
        if (messageService != null) {
            messageService.reload();
        }
        if (cache != null) {
            cache.refreshAsync(null);
        }
    }
}
