package ru.zloy.eco.placeholder;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import ru.zloy.eco.EcoManager;
import ru.zloy.eco.Main;
import ru.zloy.eco.utils.Utils;

public class EcoPlaceholders {

    private static final String HAVE_PREFIX = "%zeconomy_have_";
    private static final String TOP_PREFIX = "%zeconomy_top_";
    private static final String BALANCE_BY_PREFIX = "%zeconomy_balance_";

    private final Main plugin;

    public EcoPlaceholders(Main plugin) {
        this.plugin = plugin;
    }

    public void register() {
        Bukkit.getServicesManager().register(
            EcoPlaceholders.class, this, this.plugin,
            org.bukkit.plugin.ServicePriority.Normal
        );
    }

    public void unregister() {
        Bukkit.getServicesManager().unregisterAll(this.plugin);
    }

    public String replace(Player player, String text) {
        if (player == null || text == null || !text.contains("%zeconomy_")) {
            return text;
        }

        EcoManager manager = this.plugin.getEcoManager();
        long balance = manager.getBalance(player);
        text = text.replace("%zeconomy_balance%", String.valueOf(balance));

        text = text.replace("%zeconomy_balance_formatted%", Utils.number(balance));
        text = text.replace("%zeconomy_balance_formated%", Utils.number(balance));
        if (text.contains(HAVE_PREFIX)) {
            text = replaceHave(text, balance);
        }

        if (text.contains(BALANCE_BY_PREFIX)) {
            text = replaceBalanceByName(text);
        }

        if (text.contains(TOP_PREFIX)) {
            text = this.replaceTop(text, player.getName());
        }

        return text;
    }

    private String replaceBalanceByName(String text) {
        StringBuilder result = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            int start = text.indexOf(BALANCE_BY_PREFIX, i);
            if (start < 0) {
                result.append(text, i, text.length());
                break;
            }

            result.append(text, i, start);
            int end = text.indexOf('%', start + BALANCE_BY_PREFIX.length());
            if (end < 0) {
                result.append(text, start, text.length());
                break;
            }

            String spec = text.substring(start + BALANCE_BY_PREFIX.length(), end);
            boolean formatted = false;
            if (spec.startsWith("formatted_")) {
                formatted = true;
                spec = spec.substring("formatted_".length());
            }

            if (spec.isEmpty()) {
                result.append(text, start, end + 1);
            } else {
                long value = this.plugin.getEcoManager().getBalance(spec);
                result.append(formatted ? Utils.number(value) : String.valueOf(value));
            }
            i = end + 1;
        }
        return result.toString();
    }

    private String replaceTop(String text, String playerName) {
        ru.zloy.eco.data.TopCache cache = this.plugin.getTopCache();
        cache.refreshIfStale();
        text = text.replace("%zeconomy_top_position%", String.valueOf(cache.rank(playerName)));
        StringBuilder result = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            int start = text.indexOf(TOP_PREFIX, i);
            if (start < 0) {
                result.append(text, i, text.length());
                break;
            }

            result.append(text, i, start);
            int end = text.indexOf('%', start + TOP_PREFIX.length());
            if (end < 0) {
                result.append(text, start, text.length());
                break;
            }

            String kind = text.substring(start + TOP_PREFIX.length(), end);
            int underscore = kind.indexOf('_');
            if (underscore > 0) {
                String type = kind.substring(0, underscore);
                try {
                    int n = Integer.parseInt(kind.substring(underscore + 1));
                    if (type.equals("name")) {
                        result.append(cache.nameAt(n));
                    } else if (type.equals("balance")) {
                        result.append(Utils.number(cache.balanceAt(n)));
                    } else {
                        result.append(text, start, end + 1);
                    }
                } catch (NumberFormatException e) {
                    result.append(Utils.placeholderBadNumber(this.plugin));
                }
            } else {
                result.append(text, start, end + 1);
            }
            i = end + 1;
        }
        return result.toString();
    }

    private String replaceHave(String text, long balance) {
        StringBuilder result = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            int start = text.indexOf(HAVE_PREFIX, i);
            if (start < 0) {
                result.append(text, i, text.length());
                break;
            }

            result.append(text, i, start);
            int end = text.indexOf('%', start + HAVE_PREFIX.length());
            if (end < 0) {
                result.append(text, start, text.length());
                break;
            }

            String amountPart = text.substring(start + HAVE_PREFIX.length(), end);
            try {
                long amount = Long.parseLong(amountPart);
                result.append(balance >= amount ? "allow" : "deny");
            } catch (NumberFormatException e) {
                result.append(Utils.placeholderBadNumber(this.plugin));
            }
            i = end + 1;
        }
        return result.toString();
    }

    public String balance(Player player) {
        return String.valueOf(this.plugin.getEcoManager().getBalance(player));
    }

    public String balanceFormatted(Player player) {
        return Utils.number(this.plugin.getEcoManager().getBalance(player));
    }

    public String have(Player player, long amount) {
        return this.plugin.getEcoManager().getBalance(player) >= amount ? "allow" : "deny";
    }

    public String balanceOf(String playerName) {
        return String.valueOf(this.plugin.getEcoManager().getBalance(playerName));
    }

    public String balanceFormattedOf(String playerName) {
        return Utils.number(this.plugin.getEcoManager().getBalance(playerName));
    }

    public String topPosition(String playerName) {
        return String.valueOf(this.plugin.getTopCache().rank(playerName));
    }

    public String topName(int n) {
        return this.plugin.getTopCache().nameAt(n);
    }

    public String topBalance(int n) {
        return Utils.number(this.plugin.getTopCache().balanceAt(n));
    }
}
