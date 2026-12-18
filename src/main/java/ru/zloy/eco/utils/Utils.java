package ru.zloy.eco.utils;

import java.util.Locale;

import org.bukkit.plugin.java.JavaPlugin;

import ru.zloy.eco.Message;

public final class Utils {

    private Utils() {
    }

    public static String placeholderBadNumber(JavaPlugin plugin) {
        return plugin.getConfig().getString("placeholder.error-number", "{неверный формат числа}");
    }

    public static String placeholderBadFormat(JavaPlugin plugin) {
        return plugin.getConfig().getString("placeholder.error-format", "{неверный формат}");
    }

    public static String number(long value) {
        if (value < 0L) {
            return "-" + number(-value);
        }
        return String.format(Locale.US, "%,d", value).replace(',', '.');
    }

    public static String vaultFormat(long amount) {
        long abs = Math.abs(amount) % 100L;
        if (abs >= 11L && abs <= 14L) {
            return Message.vaultOthers();
        }

        switch ((int) (abs % 10L)) {
            case 1:
                return Message.vaultOne();
            case 2:
            case 3:
            case 4:
                return Message.vaultTwo();
            default:
                return Message.vaultOthers();
        }
    }
}
