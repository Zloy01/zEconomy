package ru.zloy.eco.commands;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import ru.zloy.eco.EcoManager;
import ru.zloy.eco.Main;
import ru.zloy.eco.Message;
import ru.zloy.eco.data.HistoryPage;
import ru.zloy.eco.utils.Utils;

public class Eco implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS =
            Arrays.asList("give", "take", "set", "giveall", "history", "migrate", "export", "import", "reload");

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("zeconomy.admin")) {
            Message.send(sender, "permission");
            return true;
        }
        if (args.length == 0) {
            Message.send(sender, "help");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload":
                Main.getInstance().reloadPlugin();
                Message.send(sender, "reload");
                return true;
            case "giveall":
                this.giveAll(sender, args);
                return true;
            case "history":
                this.history(sender, args);
                return true;
            case "migrate":
                this.migrate(sender, args);
                return true;
            case "export":
                this.export(sender);
                return true;
            case "import":
                this.importCsv(sender);
                return true;
            default:
                this.changeBalance(sender, args);
                return true;
        }
    }

    private void changeBalance(CommandSender sender, String[] args) {
        if (args.length != 3) {
            Message.send(sender, "help");
            return;
        }

        long amount;
        try {
            amount = Long.parseLong(args[2]);
        } catch (NumberFormatException e) {
            Message.send(sender, "error-format");
            return;
        }
        if (amount < 0L) {
            Message.send(sender, "error-format");
            return;
        }

        EcoManager manager = Main.getInstance().getEcoManager();
        String playerName = args[1];
        String amountText = Utils.number(amount);
        String vaultFormat = Utils.vaultFormat(amount);
        String message;
        switch (args[0].toLowerCase()) {
            case "give":
                manager.give(playerName, amount);
                manager.history("GIVE", sender.getName(), playerName, amount);
                message = Message.adminGive(playerName, amountText, vaultFormat);
                break;
            case "take":
                manager.take(playerName, amount);
                manager.history("TAKE", sender.getName(), playerName, amount);
                message = Message.adminTake(playerName, amountText, vaultFormat);
                break;
            case "set": {
                long min = Main.getInstance().getConfig().getLong("min-set-amount", 0L);
                if (amount < min) {
                    Message.send(sender, "min-set", "%min%", String.valueOf(min));
                    return;
                }

                manager.set(playerName, amount);
                manager.history("SET", sender.getName(), playerName, amount);
                message = Message.adminSet(playerName, amountText, vaultFormat);
                break;
            }
            default:
                Message.send(sender, "help");
                return;
        }

        sender.sendMessage(message);
    }

    private void giveAll(CommandSender sender, String[] args) {
        if (args.length != 2) {
            sender.sendMessage(Message.get("giveall.usage"));
            return;
        }
        long amount;
        try {
            amount = Long.parseLong(args[1]);
        } catch (NumberFormatException e) {
            Message.send(sender, "error-format");
            return;
        }

        if (amount < 0L) {
            Message.send(sender, "error-format");
            return;
        }

        int count = Main.getInstance().getEcoManager().giveAll(sender.getName(), amount);
        Message.send(sender, "giveall.sent",
            "%count%", String.valueOf(count),
            "%amount%", Utils.number(amount),
            "%vault-format%", Utils.vaultFormat(amount));
    }

    private void history(CommandSender sender, String[] args) {
        if (args.length < 2 || args.length > 3) {
            sender.sendMessage(Message.get("history.usage"));
            return;
        }
        int page = 1;
        if (args.length == 3) {
            try {
                page = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                sender.sendMessage(Message.get("history.usage"));
                return;
            }
            if (page < 1) {
                page = 1;
            }
        }

        final String target = args[1];
        final int currentPage = page;
        final int size = 10;
        final String header = Message.get("history.header");
        final String entryLine = Message.get("history.entry");
        final String empty = Message.get("history.empty");

        Main.getInstance().getDB().supply(() -> {
            try {
                return Main.getInstance().getDB().getHistoryPage(target, currentPage, size);
            } catch (java.sql.SQLException e) {
                throw new RuntimeException(e);
            }
        })
            .thenAccept(hp -> Bukkit.getScheduler().runTask(Main.getInstance(), () -> {
                if (hp.getEntries().isEmpty()) {
                    sender.sendMessage(empty);
                    return;
                }

                sender.sendMessage(header
                    .replace("%player%", target)
                    .replace("%page%", String.valueOf(currentPage))
                    .replace("%pages%", String.valueOf(hp.getPages(size))));

                for (ru.zloy.eco.data.HistoryEntry e : hp.getEntries()) {
                    sender.sendMessage(entryLine
                        .replace("%time%", e.getTime())
                        .replace("%type%", e.getType())
                        .replace("%sender%", e.getSender())
                        .replace("%amount%", Utils.number(e.getAmount()))
                        .replace("%vault-format%", Utils.vaultFormat(e.getAmount())));
                }
            }))
            .exceptionally(e -> {
                Main.getInstance().getLogger().log(Level.SEVERE, "Не удалось прочитать историю", e);
                return null;
            });
    }

    private void migrate(CommandSender sender, String[] args) {
        if (args.length != 2) {
            sender.sendMessage(Message.get("migrate.invalid"));
            return;
        }

        String target = args[1].toLowerCase();
        if (!target.equals("sqlite") && !target.equals("mysql")) {
            sender.sendMessage(Message.get("migrate.invalid"));
            return;
        }

        String current = Main.getInstance().getConfig().getString("database.type", "sqlite").toLowerCase();
        if (target.equals(current)) {
            sender.sendMessage(Message.get("migrate.same"));
            return;
        }

        final boolean toMysql = target.equals("mysql");
        final String done = Message.get("migrate.done");
        final String fail = Message.get("migrate.fail");
        Message.send(sender, "migrate.start", "%target%", target);

        Main.getInstance().getDB().submit(() -> {
            try {
                long[] counts = Main.getInstance().getDB().migrateTo(toMysql);
                Bukkit.getScheduler().runTask(Main.getInstance(), () -> {
                    Main.getInstance().getTopCache().markDirty();
                    sender.sendMessage(done
                        .replace("%players%", String.valueOf(counts[0]))
                        .replace("%history%", String.valueOf(counts[1]))
                        .replace("%target%", target));
                });
            } catch (Exception e) {
                Bukkit.getScheduler().runTask(Main.getInstance(), () ->
                    sender.sendMessage(fail.replace("%error%", e.getMessage())));
            }
        });
    }

    private void export(CommandSender sender) {
        File file = new File(Main.getInstance().getDataFolder(), "balances-export.csv");
        final String msg = Message.get("export");
        final String fail = Message.get("migrate.fail");
        Main.getInstance().getDB().submit(() -> {
            try {
                final int count = Main.getInstance().getDB().exportCSV(file);
                Bukkit.getScheduler().runTask(Main.getInstance(), () ->
                    sender.sendMessage(msg.replace("%count%", String.valueOf(count))));
            } catch (Exception e) {
                Bukkit.getScheduler().runTask(Main.getInstance(), () ->
                    sender.sendMessage(fail.replace("%error%", e.getMessage())));
            }
        });
    }

    private void importCsv(CommandSender sender) {
        File file = new File(Main.getInstance().getDataFolder(), "balances-import.csv");
        if (!file.exists()) {
            sender.sendMessage(Message.get("import-missing"));
            return;
        }

        final String msg = Message.get("import");
        final String fail = Message.get("migrate.fail");
        Main.getInstance().getDB().submit(() -> {
            try {
                final int count = Main.getInstance().getDB().importCSV(file);
                Bukkit.getScheduler().runTask(Main.getInstance(), () -> {
                    Main.getInstance().getTopCache().markDirty();
                    sender.sendMessage(msg.replace("%count%", String.valueOf(count)));
                });
            } catch (Exception e) {
                Bukkit.getScheduler().runTask(Main.getInstance(), () ->
                    sender.sendMessage(fail.replace("%error%", e.getMessage())));
            }
        });
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("zeconomy.admin")) {
            return null;
        }

        if (args.length == 1) {
            List<String> result = new ArrayList<>();
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(args[0].toLowerCase())) {
                    result.add(sub);
                }
            }
            return result;
        }

        if (args.length == 2) {
            String sub = args[0].toLowerCase();
            if (sub.equals("migrate")) {
                List<String> result = new ArrayList<>();
                for (String t : Arrays.asList("sqlite", "mysql")) {
                    if (t.startsWith(args[1].toLowerCase())) {
                        result.add(t);
                    }
                }
                return result;
            }

            if (sub.equals("history") || sub.equals("give") || sub.equals("take") || sub.equals("set")) {
                List<String> result = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                        result.add(p.getName());
                    }
                }
                return result;
            }
        }
        return null;
    }
}
