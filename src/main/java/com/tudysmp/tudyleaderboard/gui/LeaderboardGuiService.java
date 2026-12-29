package com.tudysmp.tudyleaderboard.gui;

import com.tudysmp.tudyleaderboard.model.LeaderboardCategory;
import com.tudysmp.tudyleaderboard.service.LeaderboardCache;
import com.tudysmp.tudyleaderboard.service.MessageService;
import com.tudysmp.tudyleaderboard.service.SoundService;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SuppressWarnings("UnstableApiUsage")
public final class LeaderboardGuiService {

    public static final int ENTRIES_PER_PAGE = 36;
    public static final int SLOT_PREV = 48;
    public static final int SLOT_SELF = 49;
    public static final int SLOT_NEXT = 50;
    public static final int SLOT_SEARCH = 51;
    public static final int SLOT_REFRESH = 52;

    public static final class LeaderboardHolder implements InventoryHolder {
        private final LeaderboardCategory category;
        private final int page;
        private final Map<Integer, String> slotPlayerNames = new HashMap<>();
        private Inventory inventory;

        public LeaderboardHolder(LeaderboardCategory category, int page) {
            this.category = category;
            this.page = page;
        }

        public LeaderboardCategory category() {
            return category;
        }

        public int page() {
            return page;
        }

        public Map<Integer, String> slotPlayerNames() {
            return slotPlayerNames;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    private final JavaPlugin plugin;
    private final LeaderboardCache cache;
    private final MessageService messageService;
    private final SoundService soundService;

    public LeaderboardGuiService(
            JavaPlugin plugin,
            LeaderboardCache cache,
            MessageService messageService,
            SoundService soundService
    ) {
        this.plugin = plugin;
        this.cache = cache;
        this.messageService = messageService;
        this.soundService = soundService;
    }

    public int getMaxPages() {
        return Math.max(1, plugin.getConfig().getInt("cache.max-pages", 10));
    }

    public void openLeaderboard(Player player, LeaderboardCategory category, int requestedPage) {
        FileConfiguration cfg = plugin.getConfig();
        List<LeaderboardCache.Entry> allEntries = cache.getEntries(category);

        int maxDisplayEntries = getMaxPages() * ENTRIES_PER_PAGE;
        int displaySize = Math.min(allEntries.size(), maxDisplayEntries);
        int totalPages = Math.max(1, Math.min(getMaxPages(), (int) Math.ceil((double) displaySize / ENTRIES_PER_PAGE)));
        int page = Math.max(0, Math.min(requestedPage, totalPages - 1));

        String titleRaw = cfg.getString("gui.title", "<dark_gray>SIRALAMA · <aqua><category></aqua>");
        Component title = messageService.parse(titleRaw, Placeholder.unparsed("category", category.upperTitle()));

        LeaderboardHolder holder = new LeaderboardHolder(category, page);
        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.setInventory(inv);

        // Rows 1-4 (slots 0..35): ranked player heads
        int start = page * ENTRIES_PER_PAGE;
        int end = Math.min(displaySize, start + ENTRIES_PER_PAGE);
        for (int i = start; i < end; i++) {
            int slot = i - start;
            LeaderboardCache.Entry entry = allEntries.get(i);
            inv.setItem(slot, buildEntryHead(category, entry));
            holder.slotPlayerNames().put(slot, entry.name());
        }

        // Rows 5-6 filler
        ItemStack filler = createFiller(cfg.getString("gui.filler-material", "GRAY_STAINED_GLASS_PANE"));
        for (int slot = 36; slot < 54; slot++) {
            inv.setItem(slot, filler);
        }

        // Row 5 (slots 37..43): 7 categories
        for (LeaderboardCategory cat : LeaderboardCategory.values()) {
            boolean selected = cat == category;
            inv.setItem(cat.slot(), buildCategoryIcon(cat, selected));
        }

        // Row 6: navigation, self head, search sign, refresh
        if (page > 0) {
            Material prevMat = resolveMaterial(cfg.getString("gui.prev-page-material", "ARROW"), Material.ARROW);
            String prevName = cfg.getString("gui.prev-page-name", "<aqua>← Önceki Sayfa</aqua>");
            inv.setItem(SLOT_PREV, createItem(prevMat, prevName, List.of("<gray>Sayfa: <white>" + page + "/" + totalPages + "</white></gray>"), false));
        }

        inv.setItem(SLOT_SELF, buildSelfHead(player, category));

        if (page + 1 < totalPages) {
            Material nextMat = resolveMaterial(cfg.getString("gui.next-page-material", "ARROW"), Material.ARROW);
            String nextName = cfg.getString("gui.next-page-name", "<aqua>Sonraki Sayfa →</aqua>");
            inv.setItem(SLOT_NEXT, createItem(nextMat, nextName, List.of("<gray>Sayfa: <white>" + (page + 2) + "/" + totalPages + "</white></gray>"), false));
        }

        Material searchMat = resolveMaterial(cfg.getString("gui.search-material", "OAK_SIGN"), Material.OAK_SIGN);
        inv.setItem(SLOT_SEARCH, createItem(
                searchMat,
                cfg.getString("gui.search-name", "<aqua>ARA</aqua>"),
                cfg.getStringList("gui.search-lore"),
                false
        ));

        Material refreshMat = resolveMaterial(cfg.getString("gui.refresh-material", "TARGET"), Material.TARGET);
        inv.setItem(SLOT_REFRESH, createItem(
                refreshMat,
                cfg.getString("gui.refresh-name", "<aqua>YENİLE</aqua>"),
                cfg.getStringList("gui.refresh-lore"),
                false
        ));

        player.openInventory(inv);
        soundService.play(player, "gui-open");
    }

    public void openSearchDialog(Player player, LeaderboardCategory category, int returnPage) {
        Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(messageService.parse(
                                messageService.getString("dialog.search-title", "<aqua>ꜱᴇᴀʀᴄʜ ᴘʟᴀʏᴇʀ · <category></aqua>"),
                                Placeholder.unparsed("category", category.upperTitle())
                        ))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .body(List.of(DialogBody.plainMessage(
                                messageService.parse(messageService.getString("dialog.search-body", "<gray>Enter the player name to look up their rank:</gray>"))
                        )))
                        .inputs(List.of(
                                DialogInput.text("player_name", messageService.parse(messageService.getString("dialog.search-input", "<white>Player Name</white>")))
                                        .width(200)
                                        .maxLength(32)
                                        .build()
                        ))
                        .build())
                .type(DialogType.confirmation(
                        ActionButton.builder(messageService.parse(messageService.getString("dialog.search-button", "<green>Search</green>")))
                                .width(120)
                                .action(DialogAction.customClick(
                                        (view, audience) -> {
                                            if (!(audience instanceof Player p)) {
                                                return;
                                            }
                                            String query = view.getText("player_name");
                                            handleSearchQuery(p, category, returnPage, query);
                                        },
                                        ClickCallback.Options.builder().uses(1).build()
                                ))
                                .build(),
                        ActionButton.builder(messageService.parse(messageService.getString("dialog.cancel-button", "<red>Cancel</red>")))
                                .width(120)
                                .action(DialogAction.customClick(
                                        (view, audience) -> {
                                            if (audience instanceof Player p) {
                                                p.getScheduler().run(plugin, t -> openLeaderboard(p, category, returnPage), null);
                                            }
                                        },
                                        ClickCallback.Options.builder().uses(1).build()
                                ))
                                .build()
                ))
        );

        player.showDialog(dialog);
    }

    private void handleSearchQuery(Player player, LeaderboardCategory category, int returnPage, String query) {
        if (query == null || query.isBlank()) {
            player.getScheduler().run(plugin, t -> openLeaderboard(player, category, returnPage), null);
            return;
        }

        LeaderboardCache.Entry found = cache.getByName(category, query);
        player.getScheduler().run(plugin, t -> {
            if (found == null) {
                messageService.send(player, "search-not-found", Placeholder.unparsed("target", query.trim()));
                soundService.play(player, "error");
                openLeaderboard(player, category, returnPage);
                return;
            }

            messageService.send(
                    player,
                    "search-result",
                    Placeholder.unparsed("target", found.name()),
                    Placeholder.unparsed("category", category.upperTitle()),
                    Placeholder.unparsed("value", found.formattedValue()),
                    Placeholder.unparsed("rank", String.valueOf(found.rank()))
            );
            soundService.play(player, "gui-click");

            int targetPage = (found.rank() - 1) / ENTRIES_PER_PAGE;
            if (targetPage < getMaxPages()) {
                openLeaderboard(player, category, targetPage);
            } else {
                openLeaderboard(player, category, returnPage);
            }
        }, null);
    }

    private ItemStack buildEntryHead(LeaderboardCategory category, LeaderboardCache.Entry entry) {
        OfflinePlayer offline = Bukkit.getOfflinePlayer(entry.uuid());
        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(offline);
            meta.displayName(Component.text(entry.name(), NamedTextColor.WHITE)
                    .decoration(TextDecoration.ITALIC, false));
            List<Component> lore = List.of(
                    Component.text(category.upperTitle() + ": ", NamedTextColor.GRAY)
                            .append(Component.text(entry.formattedValue(), NamedTextColor.AQUA))
                            .append(Component.text(" (#" + entry.rank() + ")", NamedTextColor.GREEN))
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("▸ Tıkla: İstatistikleri gör", NamedTextColor.AQUA)
                            .decoration(TextDecoration.ITALIC, false)
            );
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.values());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildSelfHead(Player player, LeaderboardCategory category) {
        LeaderboardCache.Entry self = cache.getByUuid(category, player.getUniqueId());
        String valueStr = self != null ? self.formattedValue() : "0";
        String rankStr = self != null ? "#" + self.rank() : "-";

        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(player);
            meta.displayName(Component.text(player.getName(), NamedTextColor.WHITE)
                    .decoration(TextDecoration.ITALIC, false));
            List<Component> lore = List.of(
                    Component.text(category.upperTitle() + ": ", NamedTextColor.GRAY)
                            .append(Component.text(valueStr, NamedTextColor.AQUA))
                            .append(Component.text(" (" + rankStr + ")", NamedTextColor.GREEN))
                            .decoration(TextDecoration.ITALIC, false),
                    Component.empty(),
                    Component.text("▸ Tıkla: Kendi sayfana git", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            );
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.values());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildCategoryIcon(LeaderboardCategory category, boolean selected) {
        String name = selected
                ? "<aqua>▸ " + category.upperTitle() + "</aqua>"
                : "<white>" + category.displayName() + "</white>";
        List<String> lore = selected
                ? List.of("<green>Şu an seçili kategori.</green>")
                : List.of("<gray>Bu sıralamayı görmek için tıkla.</gray>");
        return createItem(category.icon(), name, lore, selected);
    }

    private ItemStack createFiller(String materialName) {
        ItemStack stack = new ItemStack(resolveMaterial(materialName, Material.GRAY_STAINED_GLASS_PANE));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty());
            meta.addItemFlags(ItemFlag.values());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack createItem(Material material, String nameRaw, List<String> loreRaw, boolean glow) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(messageService.parse(nameRaw).decoration(TextDecoration.ITALIC, false));
            if (loreRaw != null && !loreRaw.isEmpty()) {
                List<Component> lore = new ArrayList<>(loreRaw.size());
                for (String line : loreRaw) {
                    lore.add(messageService.parse(line).decoration(TextDecoration.ITALIC, false));
                }
                meta.lore(lore);
            }
            if (glow) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            }
            meta.addItemFlags(ItemFlag.values());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private Material resolveMaterial(String name, Material fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        Material mat = Material.matchMaterial(name.trim());
        return mat != null ? mat : fallback;
    }
}
