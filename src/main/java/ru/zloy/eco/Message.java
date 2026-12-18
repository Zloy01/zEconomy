package ru.zloy.eco;

import java.util.HashMap;
import java.util.Map;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;

public final class Message {

    private static final Map<String, String> cache = new HashMap<>();

    private Message() {
    }

    public static void init(Main plugin) {
        cache.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("message");
        if (section != null) {
            load(section, "");
        }
    }

    private static void load(ConfigurationSection section, String prefix) {
        for (String key : section.getKeys(false)) {
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            if (section.isConfigurationSection(key)) {
                load(section.getConfigurationSection(key), path);
            } else if (section.isString(key)) {
                cache.put(path, color(section.getString(key, "")));
            } else if (section.isList(key)) {
                cache.put(path, color(String.join("\n", section.getStringList(path))));
            }
        }
    }

    private static String color(String text) {
        return Main.getInstance().colorize(text);
    }

    public static String get(String path) {
        return get(path, new String[0]);
    }

    public static String get(String path, String... replacements) {
        String text = cache.get(path);
        if (text == null) {
            return "{missing message: " + path + "}";
        }
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        return text;
    }

    public static void send(CommandSender sender, String path) {
        sender.sendMessage(get(path));
    }

    public static void send(CommandSender sender, String path, String... replacements) {
        sender.sendMessage(get(path, replacements));
    }

    public static String permission() {
        return get("permission");
    }

    public static String errorFormat() {
        return get("error-format");
    }

    public static String help() {
        return get("help");
    }

    public static String reload() {
        return get("reload");
    }

    public static String balanceMe(String balance, String vaultFormat) {
        return get("balance.me", "%balance%", balance, "%vault-format%", vaultFormat);
    }

    public static String balanceOther(String player, String balance, String vaultFormat) {
        return get("balance.other", "%player%", player, "%balance%", balance, "%vault-format%", vaultFormat);
    }

    public static String adminGive(String player, String amount, String vaultFormat) {
        return get("admin.give", "%player%", player, "%amount%", amount, "%vault-format%", vaultFormat);
    }

    public static String adminTake(String player, String amount, String vaultFormat) {
        return get("admin.take", "%player%", player, "%amount%", amount, "%vault-format%", vaultFormat);
    }

    public static String adminSet(String player, String amount, String vaultFormat) {
        return get("admin.set", "%player%", player, "%amount%", amount, "%vault-format%", vaultFormat);
    }

    public static String vaultOne() {
        return get("vault.one");
    }

    public static String vaultTwo() {
        return get("vault.two");
    }

    public static String vaultOthers() {
        return get("vault.others");
    }
}
