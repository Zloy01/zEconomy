package ru.zloy.eco.data;


public class HistoryEntry {

    private final String type;
    private final String sender;
    private final String player;
    private final long amount;
    private final String time;

    public HistoryEntry(String type, String sender, String player, long amount, String time) {
        this.type = type;
        this.sender = sender;
        this.player = player;
        this.amount = amount;
        this.time = time;
    }


    public HistoryEntry(String type, String sender, long amount, String time) {
        this(type, sender, null, amount, time);
    }

    public String getType() {
        return this.type;
    }

    public String getSender() {
        return this.sender;
    }

    public String getPlayer() {
        return this.player;
    }

    public long getAmount() {
        return this.amount;
    }

    public String getTime() {
        return this.time;
    }
}
