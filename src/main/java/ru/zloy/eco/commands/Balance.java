package ru.zloy.eco.commands;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import ru.zloy.eco.EcoManager;
import ru.zloy.eco.Main;
import ru.zloy.eco.Message;
import ru.zloy.eco.data.TopCache;
import ru.zloy.eco.data.TopEntry;
import ru.zloy.eco.utils.Utils;

public class Balance implements CommandExecutor, TabCompleter {

    private static final int TOP_SIZE = 10;
    private static final List<String> SUBCOMMANDS = Arrays.asList("pay", "top");

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("pay")) {
            return this.pay(sender, Arrays.copyOfRange(args, 1, args.length));
        }

        if (args.length >= 1 && args[0].equalsIgnoreCase("top")) {
            return this.top(sender);
        }

        EcoManager manager = Main.getInstance().getEcoManager();
        if (args.length == 0) {
            if (sender instanceof Player) {
                long balance = manager.getBalance((Player) sender);
                sender.sendMessage(Message.balanceMe(Utils.number(balance), Utils.vaultFormat(balance)));
            } else {
                Message.send(sender, "balance.console");
            }
            return true;
        }

        if (!sender.hasPermission("zeconomy.balance")) {
            Message.send(sender, "permission");
            return true;
        }

        long balance = manager.getBalance(args[0]);
        sender.sendMessage(Message.balanceOther(args[0], Utils.number(balance), Utils.vaultFormat(balance)));
        return true;
    }

    private boolean pay(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            Message.send(sender, "pay.only-player");
            return true;
        }
        if (!sender.hasPermission("zeconomy.pay")) {
            Message.send(sender, "permission");
            return true;
        }
        if (!Main.getInstance().getConfig().getBoolean("pay.enabled", true)) {
            Message.send(sender, "pay.disabled");
            return true;
        }
        if (args.length != 2) {
            Message.send(sender, "pay.usage");
            return true;
        }

        long amount;
        try {
            amount = Long.parseLong(args[1]);
        } catch (NumberFormatException e) {
            Message.send(sender, "error-format");
            return true;
        }
        if (amount <= 0L) {
            Message.send(sender, "error-format");
            return true;
        }
        long min = Main.getInstance().getConfig().getLong("pay.min-amount", 1L);
        if (amount < min) {
            Message.send(sender, "pay.min", "%min%", String.valueOf(min));
            return true;
        }

        Player from = (Player) sender;
        if (from.getName().equalsIgnoreCase(args[0])) {
            Message.send(sender, "pay.self");
            return true;
        }
        Player to = Bukkit.getPlayerExact(args[0]);
        if (to == null) {
            Message.send(sender, "pay.not-online", "%player%", args[0]);
            return true;
        }

        EcoManager manager = Main.getInstance().getEcoManager();
        if (!manager.transfer(from, to, amount)) {
            Message.send(sender, "pay.not-enough");
            return true;
        }

        Message.send(sender, "pay.sent", "%player%", to.getName(), "%amount%", String.valueOf(amount));
        Message.send(to, "pay.received", "%player%", from.getName(), "%amount%", String.valueOf(amount));
        return true;
    }

    private boolean top(CommandSender sender) {
        if (!sender.hasPermission("zeconomy.top")) {
            Message.send(sender, "permission");
            return true;
        }
        TopCache cache = Main.getInstance().getTopCache();
        if (cache.isFresh()) {
            this.sendTop(sender);
        } else {
            Message.send(sender, "top.loading");
            cache.refreshAsync(() -> this.sendTop(sender));
        }
        return true;
    }

    private void sendTop(CommandSender sender) {
        if (sender instanceof Player && !((Player) sender).isOnline()) {
            return;
        }

        List<TopEntry> entries = Main.getInstance().getTopCache().getEntries();
        if (entries.isEmpty()) {
            Message.send(sender, "top.empty");
            return;
        }

        int size = Math.min(TOP_SIZE, entries.size());
        sender.sendMessage(Message.get("top.header", "%size%", String.valueOf(size)));
        for (int i = 0; i < size; i++) {
            TopEntry entry = entries.get(i);
            sender.sendMessage(Message.get("top.entry",
                "%position%", String.valueOf(i + 1),
                "%player%", entry.getName(),
                "%balance%", Utils.number(entry.getBalance()),
                "%vault-format%", Utils.vaultFormat(entry.getBalance())));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> result = new ArrayList<>();
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(args[0].toLowerCase())) {
                    result.add(sub);
                }
            }

            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[0].toLowerCase())) {
                    result.add(p.getName());
                }
            }
            return result;
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("pay")) {
            List<String> result = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                    result.add(p.getName());
                }
            }
            return result;
        }

        return null;
    }
}
