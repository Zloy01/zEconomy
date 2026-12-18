package ru.zloy.eco;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import ru.zloy.eco.db.Database;

public class EcoManager {

    private final Main plugin;
    private final Map<UUID, EcoPlayer> players = new ConcurrentHashMap<>();
    private final Map<String, long[]> offlineCache = new ConcurrentHashMap<>();

    public EcoManager(Main plugin) {
        this.plugin = plugin;
    }

    public void disable() {
        for (EcoPlayer ecoPlayer : this.players.values()) {
            ecoPlayer.save();
        }
        this.players.clear();
    }

    public void give(String playerName, long amount) {
        EcoPlayer ep = this.getOnline(playerName);
        if (ep != null) {
            ep.add(amount);
            this.saveIfInstant(ep);
            this.invalidateOffline(playerName);
            this.plugin.getTopCache().markDirty();
        } else {
            this.offlineUpdate(playerName, amount, false);
        }
    }

    public void take(String playerName, long amount) {
        EcoPlayer ep = this.getOnline(playerName);
        if (ep != null) {
            ep.add(-amount);
            this.saveIfInstant(ep);
            this.invalidateOffline(playerName);
            this.plugin.getTopCache().markDirty();
        } else {
            this.offlineUpdate(playerName, -amount, true);
        }
    }

    public void set(String playerName, long amount) {
        EcoPlayer ep = this.getOnline(playerName);
        if (ep != null) {
            ep.set(amount);
            this.saveIfInstant(ep);
            this.plugin.getTopCache().markDirty();
        } else {
            this.invalidateOffline(playerName);
            this.plugin.getDB().setBalance(playerName, amount);
            this.plugin.getTopCache().markDirty();
        }
    }

    public boolean transfer(Player from, Player to, long amount) {
        EcoPlayer fromEco = this.players.get(from.getUniqueId());
        EcoPlayer toEco = this.players.get(to.getUniqueId());
        if (fromEco == null || toEco == null) {
            return false;
        }

        if (!fromEco.have(amount)) {
            return false;
        }

        fromEco.add(-amount);
        toEco.add(amount);
        this.saveIfInstant(fromEco);
        this.saveIfInstant(toEco);
        this.plugin.getTopCache().markDirty();
        this.history("PAY", from.getName(), to.getName(), amount);
        return true;
    }

    public int giveAll(String senderName, long amount) {
        int count = 0;
        for (EcoPlayer ep : this.players.values()) {
            ep.add(amount);
            this.saveIfInstant(ep);
            this.history("GIVEALL", senderName, ep.getPlayer().getName(), amount);
            count++;
        }
        this.plugin.getTopCache().markDirty();
        return count;
    }

    private void saveIfInstant(EcoPlayer ep) {
        if (this.plugin.getConfig().getBoolean("save-instantly", true)) {
            ep.save();
        }
    }

    public void saveAll() {
        for (EcoPlayer ep : this.players.values()) {
            ep.save();
        }
    }

    private void offlineUpdate(String playerName, long delta, boolean floor) {
        this.invalidateOffline(playerName);
        long max = this.plugin.getConfig().getLong("max-balance", 0L);
        this.plugin.getDB().applyDelta(playerName, delta, floor, max);
        this.plugin.getTopCache().markDirty();
    }

    public long getBalance(Player p) {
        EcoPlayer ep = this.players.get(p.getUniqueId());
        return ep != null ? ep.getBalance() : 0L;
    }

    public long getBalance(String playerName) {
        EcoPlayer ep = this.getOnline(playerName);
        if (ep != null) {
            return ep.getBalance();
        }

        long[] cached = this.offlineCache.get(playerName.toLowerCase());
        if (cached != null) {
            long ttl = this.plugin.getConfig().getLong("offline-cache-seconds", 60L) * 1000L;
            if (ttl > 0L && System.currentTimeMillis() - cached[1] < ttl) {
                return cached[0];
            }
            this.offlineCache.remove(playerName.toLowerCase());
        }

        long balance;
        try {
            balance = this.plugin.getDB().getBalance(playerName);
        } catch (Exception e) {
            this.plugin.getLogger().log(Level.SEVERE, "Не удалось получить баланс " + playerName, e);
            return 0L;
        }

        if (this.plugin.getConfig().getLong("offline-cache-seconds", 60L) > 0L) {
            this.offlineCache.put(playerName.toLowerCase(), new long[] { balance, System.currentTimeMillis() });
        }
        return balance;
    }

    private void invalidateOffline(String playerName) {
        this.offlineCache.remove(playerName.toLowerCase());
    }

    public EcoPlayer load(Player p) {
        EcoPlayer ecoPlayer = new EcoPlayer(this.plugin, p);
        this.players.put(p.getUniqueId(), ecoPlayer);
        return ecoPlayer;
    }

    public void unload(Player p) {
        EcoPlayer removed = this.players.remove(p.getUniqueId());
        if (removed != null) {
            removed.save();
            this.invalidateOffline(p.getName());
        }
    }

    public EcoPlayer getEcoPlayer(Player player) {
        return this.players.get(player.getUniqueId());
    }

    public void history(String type, String sender, String player, long amount) {
        this.plugin.getOperationLogger().log(type, sender, player, amount);
        this.plugin.getDB().addHistory(type, sender, player, amount);
    }

    private EcoPlayer getOnline(String playerName) {
        Player p = Bukkit.getPlayerExact(playerName);
        return p != null ? this.players.get(p.getUniqueId()) : null;
    }
}
