package ru.zloy.eco;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import ru.zloy.eco.commands.Balance;
import ru.zloy.eco.commands.Eco;
import ru.zloy.eco.data.TopCache;
import ru.zloy.eco.db.Database;
import ru.zloy.eco.placeholder.EcoPlaceholders;
import ru.zloy.eco.utils.LocalListener;
import ru.zloy.eco.utils.OperationLogger;
import ru.zloy.eco.utils.PluginExpansion;

public class Main extends JavaPlugin {

    private static Main instance;

    private Database database;
    private EcoManager ecoManager;
    private EcoPlaceholders placeholders;
    private OperationLogger operationLogger;
    private TopCache topCache;
    private List<PluginExpansion> expansions = new ArrayList<>();
    private BukkitTask autosaveTask;
    private BukkitTask topRefreshTask;

    public static Main getInstance() {
        return instance;
    }

    public Database getDB() {
        return this.database;
    }

    public EcoManager getEcoManager() {
        return this.ecoManager;
    }

    public EcoPlaceholders getPlaceholders() {
        return this.placeholders;
    }

    public OperationLogger getOperationLogger() {
        return this.operationLogger;
    }

    public TopCache getTopCache() {
        return this.topCache;
    }

    @Override
    public void onEnable() {
        instance = this;
        this.saveDefaultConfig();

        try {
            this.database = new Database(this);
            this.database.open();
            this.database.createTables();
        } catch (Exception e) {
            this.getLogger().log(Level.SEVERE, "Не удалось подключиться к базе данных: " + e.getMessage(), e);
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        Message.init(this);
        this.operationLogger = new OperationLogger(this);
        this.operationLogger.init();
        this.topCache = new TopCache(this);
        this.ecoManager = new EcoManager(this);

        for (Player p : Bukkit.getOnlinePlayers()) {
            this.ecoManager.load(p);
        }

        this.setupCommand("zbalance", new Balance());
        this.setupCommand("zeconomy", new Eco());
        Bukkit.getPluginManager().registerEvents(new LocalListener(), this);
        this.scheduleAutosave();
        this.scheduleTopRefresh();

        this.placeholders = new EcoPlaceholders(this);
        this.placeholders.register();

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            this.expansions.add(new PluginExpansion(this, "zeconomy"));
            for (PluginExpansion expansion : this.expansions) {
                PlaceholderAPI.registerExpansion(expansion);
            }
        } else {
            this.getLogger().info("PlaceholderAPI не найден - используются встроенные плейсхолдеры %zeconomy_...%");
        }

        this.sendBanner();
    }

    @Override
    public void onDisable() {
        if (this.topRefreshTask != null) {
            this.topRefreshTask.cancel();
            this.topRefreshTask = null;
        }

        if (this.ecoManager != null) {
            this.ecoManager.disable();
        }

        if (this.placeholders != null) {
            this.placeholders.unregister();
            this.placeholders = null;
        }

        for (PluginExpansion expansion : this.expansions) {
            PlaceholderAPI.unregisterExpansion(expansion);
        }

        this.expansions.clear();
        if (this.operationLogger != null) {
            this.operationLogger.close();
        }

        if (this.database != null) {
            this.database.close();
        }
    }

    private void setupCommand(String name, CommandExecutor executor) {
        PluginCommand command = Bukkit.getPluginCommand(name);
        if (command != null) {
            command.setExecutor(executor);
            if (executor instanceof org.bukkit.command.TabCompleter) {
                command.setTabCompleter((org.bukkit.command.TabCompleter) executor);
            }
        } else {
            this.getLogger().warning("Команда " + name + " не зарегистрирована (проверьте plugin.yml)");
        }
    }

    private void sendBanner() {
        this.getLogger().info("zEconomy v" + this.getDescription().getVersion()
                + " | Хранилище: " + (this.database.isMySQL() ? "MySQL" : "SQLite"));
        this.getLogger().info("Автор: t.me/x_zloy");
    }

    public void reloadPlugin() {
        this.reloadConfig();
        Message.init(this);
        this.scheduleAutosave();
        this.scheduleTopRefresh();
    }

    private void scheduleAutosave() {
        if (this.autosaveTask != null) {
            this.autosaveTask.cancel();
            this.autosaveTask = null;
        }

        long seconds = this.getConfig().getLong("autosave-seconds", 300L);
        if (seconds > 0L) {
            long ticks = seconds * 20L;
            this.autosaveTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
                if (this.database != null && this.database.isMySQL()) {
                    this.database.submit(() -> {
                        try {
                            this.database.ping();
                        } catch (java.sql.SQLException e) {
                            this.getLogger().warning("Keep-alive: соединение с БД потеряно: " + e.getMessage());
                        }
                    });
                }
                this.ecoManager.saveAll();
            }, ticks, ticks);
        }
    }

    private void scheduleTopRefresh() {
        if (this.topRefreshTask != null) {
            this.topRefreshTask.cancel();
            this.topRefreshTask = null;
        }
        long seconds = this.getConfig().getLong("top-cache-seconds", 60L);
        if (seconds > 0L && this.topCache != null) {
            long ticks = seconds * 20L;
            this.topRefreshTask = Bukkit.getScheduler().runTaskTimer(this, this.topCache::refreshIfStale, ticks, ticks);
        }
    }

    public String colorize(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
