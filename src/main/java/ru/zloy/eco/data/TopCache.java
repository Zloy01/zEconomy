package ru.zloy.eco.data;

import java.util.Collections;
import java.util.List;

import org.bukkit.Bukkit;

import ru.zloy.eco.Main;



public class TopCache {

    private final Main plugin;
    private volatile List<TopEntry> entries = Collections.emptyList();
    private volatile long lastUpdate = 0L;
    private volatile boolean refreshing = false;
    private volatile boolean dirty = false;

    public TopCache(Main plugin) {
        this.plugin = plugin;
    }

    public void markDirty() {
        this.dirty = true;
    }

    private long ttlMs() {
        return this.plugin.getConfig().getLong("top-cache-seconds", 60L) * 1000L;
    }

    public boolean isFresh() {
        return System.currentTimeMillis() - this.lastUpdate < this.ttlMs();
    }


    public void refreshAsync(final Runnable callback) {
        if (this.refreshing) {
            return;
        }
        this.refreshing = true;
        this.plugin.getDB().supply(() -> {
            try {
                return this.plugin.getDB().getTop(100);
            } catch (java.sql.SQLException e) {
                throw new RuntimeException(e);
            }
        })
                .thenAccept(list -> {
                    this.entries = list;
                    this.lastUpdate = System.currentTimeMillis();
                    this.dirty = false;
                    this.refreshing = false;
                    if (callback != null) {
                        Bukkit.getScheduler().runTask(this.plugin, callback);
                    }
                })
                .exceptionally(e -> {
                    this.refreshing = false;
                    this.plugin.getLogger().warning("Не удалось обновить топ балансов: " + e.getMessage());
                    return null;
                });
    }


    public void refreshIfStale() {
        if ((this.dirty && System.currentTimeMillis() - this.lastUpdate >= 1000L) || !this.isFresh()) {
            this.refreshAsync(null);
        }
    }

    public List<TopEntry> getEntries() {
        return this.entries;
    }


    public int rank(String playerName) {
        List<TopEntry> list = this.entries;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getName().equalsIgnoreCase(playerName)) {
                return i + 1;
            }
        }
        return 0;
    }


    public String nameAt(int n) {
        List<TopEntry> list = this.entries;
        return n >= 1 && n <= list.size() ? list.get(n - 1).getName() : "-";
    }


    public long balanceAt(int n) {
        List<TopEntry> list = this.entries;
        return n >= 1 && n <= list.size() ? list.get(n - 1).getBalance() : 0L;
    }
}
