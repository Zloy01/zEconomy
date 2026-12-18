package ru.zloy.eco.db;

import java.io.BufferedWriter;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.bukkit.configuration.ConfigurationSection;

import ru.zloy.eco.Main;
import ru.zloy.eco.data.HistoryEntry;
import ru.zloy.eco.data.HistoryPage;
import ru.zloy.eco.data.TopEntry;



public class Database {

    private final Main plugin;
    private final boolean mysql;
    private final Object lock = new Object();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "zEconomy-DB");
        t.setDaemon(true);
        return t;
    });
    private Connection connection;

    public Database(Main plugin) {
        this.plugin = plugin;
        this.mysql = "mysql".equalsIgnoreCase(plugin.getConfig().getString("database.type", "sqlite"));
    }

    public boolean isMySQL() {
        return this.mysql;
    }



    public void open() throws SQLException {
        synchronized (this.lock) {
            this.closeConnection();
            try {
                Class.forName(this.mysql ? "org.mariadb.jdbc.Driver" : "org.sqlite.JDBC");
            } catch (ClassNotFoundException e) {
                throw new SQLException("Не найден JDBC-драйвер", e);
            }
            this.connection = DriverManager.getConnection(this.buildUrl(this.mysql));
        }
    }

    public void close() {
        this.executor.shutdown();
        try {
            this.executor.awaitTermination(15L, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        synchronized (this.lock) {
            this.closeConnection();
        }
    }

    private void closeConnection() {
        try {
            if (this.connection != null && !this.connection.isClosed()) {
                this.connection.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        this.connection = null;
    }

    private String buildUrl(boolean mysql) {
        if (mysql) {
            ConfigurationSection s = this.plugin.getConfig().getConfigurationSection("database.mysql");
            String host = s.getString("host", "127.0.0.1");
            String port = s.getString("port", "3306");
            String database = s.getString("database", "zeconomy");
            String user = s.getString("user", "root");
            String password = s.getString("password", "");
            return "jdbc:mariadb://" + host + ":" + port + "/" + database
                + "?user=" + user + "&password=" + password
                + "&useUnicode=true&characterEncoding=utf8&useSSL=false"
                + "&allowPublicKeyRetrieval=true&autoReconnect=true&connectTimeout=5000";
        }
        String file = this.plugin.getConfig().getString("database.sqlite.file", "database.db");
        return "jdbc:sqlite:" + new File(this.plugin.getDataFolder(), file).getAbsolutePath();
    }


    private Connection connection() throws SQLException {
        if (this.connection == null || this.connection.isClosed()) {
            this.open();
        }
        return this.connection;
    }


    public void ping() throws SQLException {
        synchronized (this.lock) {
            try (Statement st = this.connection().createStatement(); ResultSet rs = st.executeQuery("SELECT 1")) {
                rs.next();
            }
        }
    }




    @FunctionalInterface
    public interface ThrowingTask {
        void run() throws Exception;
    }


    public void submit(final ThrowingTask task) {
        this.executor.execute(() -> {
            try {
                task.run();
            } catch (Exception e) {
                this.plugin.getLogger().severe("Ошибка записи в базу: " + e.getMessage());
            }
        });
    }


    public <T> java.util.concurrent.CompletableFuture<T> supply(final Supplier<T> supplier) {
        return java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            try {
                return supplier.get();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, this.executor);
    }



    public void createTables() throws SQLException {
        synchronized (this.lock) {
            this.createTablesOn(this.connection(), this.mysql);
        }
    }

    private void createTablesOn(Connection c, boolean mysql) throws SQLException {
        try (Statement st = c.createStatement()) {
            if (mysql) {
                st.execute("CREATE TABLE IF NOT EXISTS " + this.playersTable() + " ("
                    + "player VARCHAR(32) NOT NULL,"
                    + "balance BIGINT NOT NULL DEFAULT 0,"
                    + "PRIMARY KEY (player)) DEFAULT CHARSET=utf8");
                st.execute("CREATE TABLE IF NOT EXISTS " + this.historyTable() + " ("
                    + "id INT NOT NULL AUTO_INCREMENT,"
                    + "type VARCHAR(8) NOT NULL,"
                    + "sender VARCHAR(32) NOT NULL,"
                    + "player VARCHAR(32) NOT NULL,"
                    + "amount BIGINT NOT NULL,"
                    + "time DATETIME NOT NULL,"
                    + "PRIMARY KEY (id)) DEFAULT CHARSET=utf8");
            } else {
                st.execute("CREATE TABLE IF NOT EXISTS " + this.playersTable() + " ("
                    + "player TEXT NOT NULL,"
                    + "balance INTEGER NOT NULL DEFAULT 0,"
                    + "PRIMARY KEY (player))");
                st.execute("CREATE TABLE IF NOT EXISTS " + this.historyTable() + " ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "type TEXT NOT NULL,"
                    + "sender TEXT NOT NULL,"
                    + "player TEXT NOT NULL,"
                    + "amount INTEGER NOT NULL,"
                    + "time TEXT NOT NULL)");
            }
        }
    }

    private String playersTable() {
        return this.plugin.getConfig().getString("database.table.players", "players");
    }

    private String historyTable() {
        return this.plugin.getConfig().getString("database.table.history", "history");
    }



    public boolean hasPlayer(String player) throws SQLException {
        synchronized (this.lock) {
            try (PreparedStatement ps = this.connection().prepareStatement(
                    "SELECT 1 FROM " + this.playersTable() + " WHERE player = ?")) {
                ps.setString(1, player);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        }
    }

    public long getBalance(String player) throws SQLException {
        synchronized (this.lock) {
            return this.getBalanceNow(player);
        }
    }

    private long getBalanceNow(String player) throws SQLException {
        try (PreparedStatement ps = this.connection().prepareStatement(
                "SELECT balance FROM " + this.playersTable() + " WHERE player = ?")) {
            ps.setString(1, player);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }


    public void setBalance(final String player, final long amount) {
        this.submit(() -> this.setBalanceNow(player, amount));
    }

    private void setBalanceNow(String player, long amount) throws SQLException {
        synchronized (this.lock) {
            Connection c = this.connection();
            boolean autoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE " + this.playersTable() + " SET balance = ? WHERE player = ?")) {
                    ps.setLong(1, amount);
                    ps.setString(2, player);
                    if (ps.executeUpdate() == 0) {
                        try (PreparedStatement ins = c.prepareStatement(
                                "INSERT INTO " + this.playersTable() + " (player, balance) VALUES (?, ?)")) {
                            ins.setString(1, player);
                            ins.setLong(2, amount);
                            ins.executeUpdate();
                        }
                    }
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(autoCommit);
            }
        }
    }



    public void applyDelta(final String player, final long delta, final boolean floor, final long maxBalance) {
        this.submit(() -> {
            synchronized (this.lock) {
                long balance = this.getBalanceNow(player) + delta;
                if (floor && balance < 0L) {
                    balance = 0L;
                }

                if (maxBalance > 0L && balance > maxBalance) {
                    balance = maxBalance;
                }

                this.setBalanceNow(player, balance);
            }
        });
    }



    public void addHistory(final String type, final String sender, final String player, final long amount) {
        this.submit(() -> this.addHistoryNow(type, sender, player, amount));
    }

    private void addHistoryNow(String type, String sender, String player, long amount) throws SQLException {
        synchronized (this.lock) {
            String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
            try (PreparedStatement ps = this.connection().prepareStatement(
                    "INSERT INTO " + this.historyTable() + " (type, sender, player, amount, time) VALUES (?, ?, ?, ?, ?)")) {
                ps.setString(1, type);
                ps.setString(2, sender);
                ps.setString(3, player);
                ps.setLong(4, amount);
                ps.setString(5, time);
                ps.executeUpdate();
            }
        }
    }

    public HistoryPage getHistoryPage(String player, int page, int size) throws SQLException {
        synchronized (this.lock) {
            int total = 0;
            try (PreparedStatement ps = this.connection().prepareStatement(
                    "SELECT COUNT(*) FROM " + this.historyTable() + " WHERE player = ?")) {
                ps.setString(1, player);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        total = rs.getInt(1);
                    }
                }
            }

            List<HistoryEntry> entries = new ArrayList<>();
            if (total > 0) {
                try (PreparedStatement ps = this.connection().prepareStatement(
                        "SELECT type, sender, amount, time FROM " + this.historyTable()
                            + " WHERE player = ? ORDER BY id DESC LIMIT ? OFFSET ?")) {
                    ps.setString(1, player);
                    ps.setInt(2, size);
                    ps.setInt(3, (page - 1) * size);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            entries.add(new HistoryEntry(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getString(4)));
                        }
                    }
                }
            }

            return new HistoryPage(entries, total);
        }
    }



    public List<TopEntry> getTop(int limit) throws SQLException {
        synchronized (this.lock) {
            List<TopEntry> list = new ArrayList<>();
            try (PreparedStatement ps = this.connection().prepareStatement(
                    "SELECT player, balance FROM " + this.playersTable() + " ORDER BY balance DESC LIMIT ?")) {
                ps.setInt(1, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new TopEntry(rs.getString(1), rs.getLong(2)));
                    }
                }
            }
            return list;
        }
    }



    public int exportCSV(File file) throws Exception {
        synchronized (this.lock) {
            int count = 0;
            try (BufferedWriter w = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
                w.write("player,balance");
                w.newLine();
                while (true) {
                    List<TopEntry> batch = new ArrayList<>();
                    try (PreparedStatement ps = this.connection().prepareStatement(
                            "SELECT player, balance FROM " + this.playersTable() + " ORDER BY player LIMIT 1000 OFFSET ?")) {
                        ps.setInt(1, count);
                        try (ResultSet rs = ps.executeQuery()) {
                            while (rs.next()) {
                                batch.add(new TopEntry(rs.getString(1), rs.getLong(2)));
                            }
                        }
                    }

                    if (batch.isEmpty()) {
                        break;
                    }

                    for (TopEntry e : batch) {
                        w.write(e.getName() + "," + e.getBalance());
                        w.newLine();
                        count++;
                    }

                    if (batch.size() < 1000) {
                        break;
                    }
                }
            }
            return count;
        }
    }

    public int importCSV(File file) throws Exception {
        List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        int count = 0;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.equalsIgnoreCase("player,balance")) {
                continue;
            }

            int idx = line.lastIndexOf(',');
            if (idx <= 0) {
                continue;
            }

            String name = line.substring(0, idx).trim();
            String balancePart = line.substring(idx + 1).trim();
            if (name.isEmpty() || name.length() > 32) {
                continue;
            }

            long amount;
            try {
                amount = Long.parseLong(balancePart);
            } catch (NumberFormatException e) {
                continue;
            }

            synchronized (this.lock) {
                this.setBalanceNow(name, Math.max(0L, amount));
            }

            count++;
        }
        return count;
    }





    public long[] migrateTo(final boolean toMysql) throws Exception {
        synchronized (this.lock) {
            try {
                Class.forName(toMysql ? "org.mariadb.jdbc.Driver" : "org.sqlite.JDBC");
            } catch (ClassNotFoundException e) {
                throw new SQLException("Не найден JDBC-драйвер цели", e);
            }

            try (Connection target = DriverManager.getConnection(this.buildUrl(toMysql))) {
                this.createTablesOn(target, toMysql);
                try (Statement st = target.createStatement()) {
                    st.execute("DELETE FROM " + this.playersTable());
                    st.execute("DELETE FROM " + this.historyTable());
                }

                long players = this.copyPlayers(target, toMysql);
                long history = this.copyHistory(target, toMysql);
                return new long[] { players, history };
            }
        }
    }

    private long copyPlayers(Connection target, boolean toMysql) throws SQLException {
        long count = 0;
        boolean autoCommit = target.getAutoCommit();
        target.setAutoCommit(false);
        try {
            while (true) {
                List<TopEntry> batch = new ArrayList<>();
                try (PreparedStatement ps = this.connection().prepareStatement(
                        "SELECT player, balance FROM " + this.playersTable() + " ORDER BY player LIMIT 1000 OFFSET ?")) {
                    ps.setInt(1, (int) count);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            batch.add(new TopEntry(rs.getString(1), rs.getLong(2)));
                        }
                    }
                }

                if (batch.isEmpty()) {
                    break;
                }

                try (PreparedStatement ins = target.prepareStatement(
                        "INSERT INTO " + this.playersTable() + " (player, balance) VALUES (?, ?)")) {
                    for (TopEntry e : batch) {
                        ins.setString(1, e.getName());
                        ins.setLong(2, e.getBalance());
                        ins.addBatch();
                    }
                    ins.executeBatch();
                }

                target.commit();
                count += batch.size();
                if (batch.size() < 1000) {
                    break;
                }
            }
        } catch (SQLException e) {
            target.rollback();
            throw e;
        } finally {
            target.setAutoCommit(autoCommit);
        }
        return count;
    }

    private long copyHistory(Connection target, boolean toMysql) throws SQLException {
        long count = 0;
        boolean autoCommit = target.getAutoCommit();
        target.setAutoCommit(false);
        try {
            while (true) {
                List<HistoryEntry> batch = new ArrayList<>();
                try (PreparedStatement ps = this.connection().prepareStatement(
                        "SELECT type, sender, player, amount, time FROM " + this.historyTable()
                                + " ORDER BY id LIMIT 1000 OFFSET ?")) {
                    ps.setInt(1, (int) count);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            batch.add(new HistoryEntry(rs.getString(1), rs.getString(2), rs.getString(3), rs.getLong(4), rs.getString(5)));
                        }
                    }
                }

                if (batch.isEmpty()) {
                    break;
                }

                try (PreparedStatement ins = target.prepareStatement(
                        "INSERT INTO " + this.historyTable() + " (type, sender, player, amount, time) VALUES (?, ?, ?, ?, ?)")) {
                    for (HistoryEntry e : batch) {
                        ins.setString(1, e.getType());
                        ins.setString(2, e.getSender());
                        ins.setString(3, e.getPlayer());
                        ins.setLong(4, e.getAmount());
                        ins.setString(5, e.getTime());
                        ins.addBatch();
                    }
                    ins.executeBatch();
                }

                target.commit();
                count += batch.size();
                if (batch.size() < 1000) {
                    break;
                }
            }
        } catch (SQLException e) {
            target.rollback();
            throw e;
        } finally {
            target.setAutoCommit(autoCommit);
        }
        return count;
    }
}
