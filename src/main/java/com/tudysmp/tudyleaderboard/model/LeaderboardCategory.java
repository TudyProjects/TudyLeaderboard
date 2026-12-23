package com.tudysmp.tudyleaderboard.model;

import org.bukkit.Material;

import java.util.Locale;

public enum LeaderboardCategory {
    KILLS("kills", "ÖLDÜRME", "Öldürme", Material.IRON_SWORD, 37),
    DEATHS("deaths", "ÖLÜM", "Ölüm", Material.SKELETON_SKULL, 38),
    MONEY("money", "PARA", "Para", Material.EMERALD, 39),
    PLAYTIME("playtime", "OYNAMA SÜRESİ", "Oynama Süresi", Material.CLOCK, 40),
    BLOCKS_PLACED("placed", "KOYULAN BLOK", "Koyulan Blok", Material.BRICKS, 41),
    BLOCKS_MINED("mined", "KIRILAN BLOK", "Kırılan Blok", Material.IRON_PICKAXE, 42),
    MOB_KILLS("mobs", "ÖLDÜRÜLEN MOB", "Öldürülen Mob", Material.ZOMBIE_HEAD, 43),
    SHARDS("shards", "SHARD", "Shard", Material.AMETHYST_SHARD, 47);

    private final String id;
    private final String upperTitle;
    private final String displayName;
    private final Material icon;
    private final int slot;

    LeaderboardCategory(String id, String upperTitle, String displayName, Material icon, int slot) {
        this.id = id;
        this.upperTitle = upperTitle;
        this.displayName = displayName;
        this.icon = icon;
        this.slot = slot;
    }

    public String id() {
        return id;
    }

    public String upperTitle() {
        return upperTitle;
    }

    public String displayName() {
        return displayName;
    }

    public Material icon() {
        return icon;
    }

    public int slot() {
        return slot;
    }

    public static LeaderboardCategory bySlot(int slot) {
        for (LeaderboardCategory cat : values()) {
            if (cat.slot == slot) {
                return cat;
            }
        }
        return null;
    }

    public static LeaderboardCategory fromArg(String arg) {
        if (arg == null) {
            return KILLS;
        }
        String lower = arg.toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "kills", "kill", "oldurme", "öldürme" -> KILLS;
            case "deaths", "death", "olum", "ölüm" -> DEATHS;
            case "money", "para", "bal", "bakiye" -> MONEY;
            case "playtime", "sure", "süre", "oynama" -> PLAYTIME;
            case "placed", "koyulan", "blokkoyma" -> BLOCKS_PLACED;
            case "mined", "kirilan", "kırılan", "blokkirma" -> BLOCKS_MINED;
            case "mobs", "mob", "yaratik", "yaratık" -> MOB_KILLS;
            case "shards", "shard" -> SHARDS;
            default -> KILLS;
        };
    }
}
