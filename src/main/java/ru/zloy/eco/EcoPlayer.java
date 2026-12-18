package ru.zloy.eco;

import java.util.logging.Level;

import org.bukkit.entity.Player;

import ru.zloy.eco.db.Database;

public class EcoPlayer {

    private final Main plugin;
    private final Player player;
    private long balance;

    public EcoPlayer(Main plugin, Player p) {
        this.plugin = plugin;
        this.player = p;
        this.load();
    }

    private void load() {
        try {
            Database db = this.plugin.getDB();
            if (!db.hasPlayer(this.player.getName())) {

                this.balance = Math.max(0L, this.plugin.getConfig().getLong("starting-balance", 0L));
                if (this.balance > 0L) {
                    this.save();
                }
            } else {
                this.balance = db.getBalance(this.player.getName());
            }
        } catch (Exception e) {
            this.plugin.getLogger().log(Level.SEVERE, "Не удалось загрузить баланс " + this.player.getName(), e);
            this.balance = 0L;
        }
    }

    public void save() {
        try {
            this.plugin.getDB().setBalance(this.player.getName(), this.balance);
        } catch (Exception e) {
            this.plugin.getLogger().log(Level.SEVERE, "Не удалось сохранить баланс " + this.player.getName(), e);
        }
    }

    private long maxBalance() {
        return this.plugin.getConfig().getLong("max-balance", 0L);
    }

    public Player getPlayer() {
        return this.player;
    }

    public long getBalance() {
        return this.balance;
    }

    public void add(long amount) {
        this.balance += amount;
        if (this.balance < 0L) {
            this.balance = 0L;
        }
        long max = this.maxBalance();
        if (max > 0L && this.balance > max) {
            this.balance = max;
        }
    }

    public void set(long amount) {
        this.balance = Math.max(0L, amount);
        long max = this.maxBalance();
        if (max > 0L && this.balance > max) {
            this.balance = max;
        }
    }

    public boolean have(long amount) {
        return this.balance >= amount;
    }
}
