package ru.zloy.eco.utils;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Bukkit;

import ru.zloy.eco.Main;

public class OperationLogger {

    private final Main plugin;
    private Logger logger;

    public OperationLogger(Main plugin) {
        this.plugin = plugin;
    }

    public void init() {
        if (!this.plugin.getConfig().getBoolean("log.operations", true)) {
            return;
        }

        try {
            File dir = new File(this.plugin.getDataFolder(), "logs");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IOException("Не удалось создать папку logs");
            }
            FileHandler handler = new FileHandler(new File(dir, "economy.log").getAbsolutePath(), 5_000_000, 5, true);
            handler.setFormatter(new java.util.logging.Formatter() {
                @Override
                public String format(java.util.logging.LogRecord record) {
                    return record.getMessage() + "\r\n";
                }
            });
            this.logger = Logger.getLogger("zEconomyOperations");
            this.logger.setUseParentHandlers(false);
            this.logger.addHandler(handler);
        } catch (IOException e) {
            this.plugin.getLogger().log(Level.WARNING, "Не удалось открыть лог операций: " + e.getMessage(), e);
            this.logger = null;
        }
    }

    public void log(String type, String sender, String player, long amount) {
        if (this.logger == null) {
            return;
        }

        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        String line = "[" + time + "] " + type + " | " + sender + " -> " + player + " | " + amount;
        this.logger.info(line);
        if (this.plugin.getConfig().getBoolean("log.console", false)) {
            Bukkit.getConsoleSender().sendMessage("§8[zEconomy] §7" + line);
        }
    }

    public void close() {
        if (this.logger != null) {
            for (java.util.logging.Handler h : this.logger.getHandlers()) {
                h.close();
            }
            this.logger = null;
        }
    }
}
