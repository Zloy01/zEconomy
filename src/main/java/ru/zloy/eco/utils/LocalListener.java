package ru.zloy.eco.utils;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import ru.zloy.eco.Main;

public class LocalListener implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST)
    public void join(PlayerJoinEvent e) {
        Main.getInstance().getEcoManager().load(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void quit(PlayerQuitEvent e) {
        Main.getInstance().getEcoManager().unload(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void chat(AsyncPlayerChatEvent e) {
        if (!Main.getInstance().getConfig().getBoolean("chat-placeholders", true)) {
            return;
        }

        String message = e.getMessage();
        if (message.contains("%zeconomy_")) {
            e.setMessage(Main.getInstance().getPlaceholders().replace(e.getPlayer(), message));
        }
    }
}
