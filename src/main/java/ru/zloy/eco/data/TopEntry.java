package ru.zloy.eco.data;


public class TopEntry {

    private final String name;
    private final long balance;

    public TopEntry(String name, long balance) {
        this.name = name;
        this.balance = balance;
    }

    public String getName() {
        return this.name;
    }

    public long getBalance() {
        return this.balance;
    }
}
