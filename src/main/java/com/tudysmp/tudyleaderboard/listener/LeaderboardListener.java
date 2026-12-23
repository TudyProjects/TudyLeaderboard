package com.tudysmp.tudyleaderboard.listener;

import com.tudysmp.tudyleaderboard.gui.LeaderboardGuiService;
import com.tudysmp.tudyleaderboard.model.LeaderboardCategory;
import com.tudysmp.tudyleaderboard.service.LeaderboardCache;
import com.tudysmp.tudyleaderboard.service.MessageService;
import com.tudysmp.tudyleaderboard.service.SoundService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class LeaderboardListener implements Listener {

    private final JavaPlugin plugin;
    private final LeaderboardCache cache;
    private final LeaderboardGuiService guiService;
    private final MessageService messageService;
    private final SoundService soundService;

    public LeaderboardListener(
            JavaPlugin plugin,
            LeaderboardCache cache,
            LeaderboardGuiService guiService,
            MessageService messageService,
            SoundService soundService
    ) {
        this.plugin = plugin;
        this.cache = cache;
        this.guiService = guiService;
        this.messageService = messageService;
        this.soundService = soundService;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof LeaderboardGuiService.LeaderboardHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof LeaderboardGuiService.LeaderboardHolder holder)) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getInventory())) {
            return;
        }

        int slot = event.getSlot();

        // Category switching (row 5: slots 37..43)
        LeaderboardCategory clickedCat = LeaderboardCategory.bySlot(slot);
        if (clickedCat != null) {
            soundService.play(player, "gui-click");
            guiService.openLeaderboard(player, clickedCat, 0);
            return;
        }

        // Previous page
        if (slot == LeaderboardGuiService.SLOT_PREV && holder.page() > 0) {
            soundService.play(player, "gui-click");
            guiService.openLeaderboard(player, holder.category(), holder.page() - 1);
            return;
        }

        // Next page
        if (slot == LeaderboardGuiService.SLOT_NEXT) {
            int maxEntries = guiService.getMaxPages() * LeaderboardGuiService.ENTRIES_PER_PAGE;
            int totalEntries = Math.min(cache.getEntries(holder.category()).size(), maxEntries);
            int totalPages = Math.max(1, (int) Math.ceil((double) totalEntries / LeaderboardGuiService.ENTRIES_PER_PAGE));
            if (holder.page() + 1 < totalPages) {
                soundService.play(player, "gui-click");
                guiService.openLeaderboard(player, holder.category(), holder.page() + 1);
            }
            return;
        }

        // Self head -> jump to own page if within max pages
        if (slot == LeaderboardGuiService.SLOT_SELF) {
            LeaderboardCache.Entry self = cache.getByUuid(holder.category(), player.getUniqueId());
            if (self != null) {
                int targetPage = (self.rank() - 1) / LeaderboardGuiService.ENTRIES_PER_PAGE;
                if (targetPage < guiService.getMaxPages()) {
                    soundService.play(player, "gui-click");
                    guiService.openLeaderboard(player, holder.category(), targetPage);
                }
            }
            return;
        }

        // Search player button (OAK_SIGN)
        if (slot == LeaderboardGuiService.SLOT_SEARCH) {
            soundService.play(player, "gui-click");
            player.closeInventory();
            guiService.openSearchDialog(player, holder.category(), holder.page());
            return;
        }

        // Refresh button (TARGET)
        if (slot == LeaderboardGuiService.SLOT_REFRESH) {
            soundService.play(player, "gui-click");
            cache.refreshAsync(() -> player.getScheduler().run(plugin, t -> {
                if (player.isOnline()) {
                    messageService.send(player, "refreshed");
                    guiService.openLeaderboard(player, holder.category(), holder.page());
                }
            }, null));
            return;
        }

        // Player head in slots 0..35 -> open /stats <player>
        String targetName = holder.slotPlayerNames().get(slot);
        if (targetName != null) {
            soundService.play(player, "gui-click");
            player.closeInventory();
            player.performCommand("stats " + targetName);
        }
    }
}
