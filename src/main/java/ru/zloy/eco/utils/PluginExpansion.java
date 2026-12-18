package ru.zloy.eco.utils;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;

import org.bukkit.entity.Player;

import ru.zloy.eco.EcoManager;
import ru.zloy.eco.Main;
import ru.zloy.eco.placeholder.EcoPlaceholders;
import ru.zloy.eco.utils.Utils;

public class PluginExpansion extends PlaceholderExpansion {

    private final Main plugin;
    private final String identifier;

    public PluginExpansion(Main plugin, String identifier) {
        this.plugin = plugin;
        this.identifier = identifier;
    }

    @Override
    public String getAuthor() {
        return "x_zloy";
    }

    @Override
    public String getIdentifier() {
        return this.identifier;
    }

    @Override
    public String getVersion() {
        return this.plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onPlaceholderRequest(Player p, String identifier) {
        if (p == null) {
            return "";
        }

        EcoManager manager = Main.getInstance().getEcoManager();
        if (identifier.equals("balance")) {
            return String.valueOf(manager.getBalance(p));
        }

        if (identifier.equals("balance_formatted") || identifier.equals("balance_formated")) {
            return Utils.number(manager.getBalance(p));
        }

        if (identifier.startsWith("balance_formatted_")) {
            return Utils.number(manager.getBalance(identifier.substring("balance_formatted_".length())));
        }

        if (identifier.startsWith("balance_formated_")) {
            return Utils.number(manager.getBalance(identifier.substring("balance_formated_".length())));
        }

        if (identifier.startsWith("balance_")) {
            return String.valueOf(manager.getBalance(identifier.substring("balance_".length())));
        }

        String[] args = identifier.split("_");

        if (args.length == 2 && args[0].equals("have")) {
            long amount;
            try {
                amount = Long.parseLong(args[1]);
            } catch (NumberFormatException e) {
                return Utils.placeholderBadNumber(this.plugin);
            }

            return manager.getBalance(p) >= amount ? "allow" : "deny";
        }

        if (args[0].equals("top")) {
            EcoPlaceholders ph = Main.getInstance().getPlaceholders();
            if (ph == null) {
                return "";
            }

            if (args.length == 2 && args[1].equals("position")) {
                return ph.topPosition(p.getName());
            }

            if (args.length == 3 && (args[1].equals("name") || args[1].equals("balance"))) {
                int n;
                try {
                    n = Integer.parseInt(args[2]);
                } catch (NumberFormatException e) {
                    return Utils.placeholderBadNumber(this.plugin);
                }
                return args[1].equals("name") ? ph.topName(n) : ph.topBalance(n);
            }
        }
        return Utils.placeholderBadFormat(this.plugin);
    }
}
