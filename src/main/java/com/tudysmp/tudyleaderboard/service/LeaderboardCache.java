package com.tudysmp.tudyleaderboard.service;

import com.tudysmp.tudyleaderboard.model.LeaderboardCategory;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LeaderboardCache {

    public record Entry(UUID uuid, String name, double value, String formattedValue, int rank) {}

    private static final DecimalFormat INT_FORMAT = new DecimalFormat("#,###");
    private static final DecimalFormat MONEY_FORMAT = new DecimalFormat("#,##0.##");
    private static final List<Material> BLOCK_MATERIALS;
    private static final List<Material> PLACEABLE_BLOCK_MATERIALS;

    static {
        List<Material> blocks = new ArrayList<>();
        List<Material> placeable = new ArrayList<>();
        for (Material m : Material.values()) {
            if (m.isBlock() && !m.isAir()) {
                blocks.add(m);
                if (m.isItem()) {
                    placeable.add(m);
                }
            }
        }
        BLOCK_MATERIALS = List.copyOf(blocks);
        PLACEABLE_BLOCK_MATERIALS = List.copyOf(placeable);
    }

    private final JavaPlugin plugin;
    private final AtomicBoolean refreshing = new AtomicBoolean(false);
    private volatile Map<LeaderboardCategory, List<Entry>> rankedLists = new EnumMap<>(LeaderboardCategory.class);
    private volatile Map<LeaderboardCategory, Map<UUID, Entry>> byUuid = new EnumMap<>(LeaderboardCategory.class);
    private volatile Map<LeaderboardCategory, Map<String, Entry>> byLowerName = new EnumMap<>(LeaderboardCategory.class);

    private Object economyProvider;
    private Method getBalanceMethod;
    private ScheduledTask refreshTask;

    public LeaderboardCache(JavaPlugin plugin) {
        this.plugin = plugin;
        for (LeaderboardCategory cat : LeaderboardCategory.values()) {
            rankedLists.put(cat, List.of());
            byUuid.put(cat, Map.of());
            byLowerName.put(cat, Map.of());
        }
        setupEconomy();
    }

    public void start() {
        long intervalSec = Math.max(15L, plugin.getConfig().getLong("cache.refresh-interval-seconds", 60L));
        refreshAsync(null);
        this.refreshTask = plugin.getServer().getAsyncScheduler().runAtFixedRate(
                plugin,
                task -> refreshSync(),
                intervalSec,
                intervalSec,
                TimeUnit.SECONDS
        );
    }

    public void stop() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
    }

    public void refreshAsync(Runnable onDone) {
        plugin.getServer().getAsyncScheduler().runNow(plugin, task -> {
            refreshSync();
            if (onDone != null) {
                onDone.run();
            }
        });
    }

    private void refreshSync() {
        if (!refreshing.compareAndSet(false, true)) {
            return;
        }
        try {
            if (economyProvider == null) {
                setupEconomy();
            }

            OfflinePlayer[] players = Bukkit.getOfflinePlayers();
            Map<UUID, Long> shardMap = fetchAllShards();
            Map<LeaderboardCategory, List<Entry>> raw = new EnumMap<>(LeaderboardCategory.class);
            for (LeaderboardCategory cat : LeaderboardCategory.values()) {
                raw.put(cat, new ArrayList<>(players.length));
            }

            for (OfflinePlayer offline : players) {
                String name = offline.getName();
                if (name == null || name.isBlank()) {
                    continue;
                }
                UUID uuid = offline.getUniqueId();

                int kills = offline.getStatistic(Statistic.PLAYER_KILLS);
                int deaths = offline.getStatistic(Statistic.DEATHS);
                int playTicks = offline.getStatistic(Statistic.PLAY_ONE_MINUTE);
                int mobKills = offline.getStatistic(Statistic.MOB_KILLS);
                double money = getBalance(offline);

                long mined = 0L;
                for (Material mat : BLOCK_MATERIALS) {
                    try {
                        mined += offline.getStatistic(Statistic.MINE_BLOCK, mat);
                    } catch (IllegalArgumentException ignored) {
                    }
                }

                long placed = 0L;
                for (Material mat : PLACEABLE_BLOCK_MATERIALS) {
                    try {
                        placed += offline.getStatistic(Statistic.USE_ITEM, mat);
                    } catch (IllegalArgumentException ignored) {
                    }
                }

                long shards = shardMap.getOrDefault(uuid, 0L);

                raw.get(LeaderboardCategory.KILLS).add(new Entry(uuid, name, kills, INT_FORMAT.format(kills), 0));
                raw.get(LeaderboardCategory.DEATHS).add(new Entry(uuid, name, deaths, INT_FORMAT.format(deaths), 0));
                raw.get(LeaderboardCategory.MONEY).add(new Entry(uuid, name, money, "$" + formatMoney(money), 0));
                raw.get(LeaderboardCategory.PLAYTIME).add(new Entry(uuid, name, playTicks, formatPlaytime(playTicks), 0));
                raw.get(LeaderboardCategory.BLOCKS_PLACED).add(new Entry(uuid, name, placed, INT_FORMAT.format(placed), 0));
                raw.get(LeaderboardCategory.BLOCKS_MINED).add(new Entry(uuid, name, mined, INT_FORMAT.format(mined), 0));
                raw.get(LeaderboardCategory.MOB_KILLS).add(new Entry(uuid, name, mobKills, INT_FORMAT.format(mobKills), 0));
                raw.get(LeaderboardCategory.SHARDS).add(new Entry(uuid, name, shards, formatShort(shards), 0));
            }

            Map<LeaderboardCategory, List<Entry>> newRanked = new EnumMap<>(LeaderboardCategory.class);
            Map<LeaderboardCategory, Map<UUID, Entry>> newByUuid = new EnumMap<>(LeaderboardCategory.class);
            Map<LeaderboardCategory, Map<String, Entry>> newByName = new EnumMap<>(LeaderboardCategory.class);

            Comparator<Entry> cmp = Comparator.comparingDouble(Entry::value).reversed()
                    .thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER);

            for (LeaderboardCategory cat : LeaderboardCategory.values()) {
                List<Entry> list = raw.get(cat);
                list.sort(cmp);

                List<Entry> ranked = new ArrayList<>(list.size());
                Map<UUID, Entry> uuidMap = new HashMap<>(list.size());
                Map<String, Entry> nameMap = new HashMap<>(list.size());

                for (int i = 0; i < list.size(); i++) {
                    Entry e = list.get(i);
                    Entry withRank = new Entry(e.uuid(), e.name(), e.value(), e.formattedValue(), i + 1);
                    ranked.add(withRank);
                    uuidMap.put(e.uuid(), withRank);
                    nameMap.put(e.name().toLowerCase(Locale.ROOT), withRank);
                }

                newRanked.put(cat, List.copyOf(ranked));
                newByUuid.put(cat, Map.copyOf(uuidMap));
                newByName.put(cat, Map.copyOf(nameMap));
            }

            this.rankedLists = newRanked;
            this.byUuid = newByUuid;
            this.byLowerName = newByName;
        } finally {
            refreshing.set(false);
        }
    }

    public List<Entry> getEntries(LeaderboardCategory category) {
        return rankedLists.getOrDefault(category, List.of());
    }

    public Entry getByUuid(LeaderboardCategory category, UUID uuid) {
        Map<UUID, Entry> map = byUuid.get(category);
        return map != null ? map.get(uuid) : null;
    }

    public Entry getByName(LeaderboardCategory category, String name) {
        if (name == null) {
            return null;
        }
        Map<String, Entry> map = byLowerName.get(category);
        return map != null ? map.get(name.trim().toLowerCase(Locale.ROOT)) : null;
    }

    private void setupEconomy() {
        try {
            Class<?> economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
            RegisteredServiceProvider<?> rsp = Bukkit.getServicesManager().getRegistration(economyClass);
            if (rsp != null) {
                this.economyProvider = rsp.getProvider();
                this.getBalanceMethod = economyClass.getMethod("getBalance", OfflinePlayer.class);
            }
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
            this.economyProvider = null;
            this.getBalanceMethod = null;
        }
    }

    private double getBalance(OfflinePlayer player) {
        if (economyProvider == null || getBalanceMethod == null) {
            return 0.0;
        }
        try {
            Object res = getBalanceMethod.invoke(economyProvider, player);
            if (res instanceof Number num) {
                return num.doubleValue();
            }
        } catch (ReflectiveOperationException ignored) {
        }
        return 0.0;
    }

    private String formatMoney(double amount) {
        return formatShort(amount);
    }

    private String formatShort(double amount) {
        if (amount >= 1_000_000_000_000.0) {
            return MONEY_FORMAT.format(amount / 1_000_000_000_000.0) + "T";
        }
        if (amount >= 1_000_000_000.0) {
            return MONEY_FORMAT.format(amount / 1_000_000_000.0) + "B";
        }
        if (amount >= 1_000_000.0) {
            return MONEY_FORMAT.format(amount / 1_000_000.0) + "M";
        }
        if (amount >= 1_000.0) {
            return MONEY_FORMAT.format(amount / 1_000.0) + "K";
        }
        return MONEY_FORMAT.format(amount);
    }

    @SuppressWarnings("unchecked")
    private Map<UUID, Long> fetchAllShards() {
        org.bukkit.plugin.Plugin shardPlugin = Bukkit.getPluginManager().getPlugin("TudyShard");
        if (shardPlugin == null || !shardPlugin.isEnabled()) {
            return Map.of();
        }
        try {
            Method m = shardPlugin.getClass().getMethod("getAllShards");
            Object res = m.invoke(shardPlugin);
            if (res instanceof Map<?, ?> map) {
                return (Map<UUID, Long>) map;
            }
        } catch (ReflectiveOperationException ignored) {
        }
        return Map.of();
    }

    private String formatPlaytime(int ticks) {
        long totalMinutes = Math.max(0L, ticks) / 1200L;
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        return hours + "s " + minutes + "d";
    }
}
