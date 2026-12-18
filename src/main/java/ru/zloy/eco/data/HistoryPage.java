package ru.zloy.eco.data;

import java.util.Collections;
import java.util.List;


public class HistoryPage {

    private final List<HistoryEntry> entries;
    private final long total;
    private final int pageSize;

    public HistoryPage(List<HistoryEntry> entries, long total) {
        this.entries = entries;
        this.total = total;
        this.pageSize = Math.max(1, entries.size());
    }

    public List<HistoryEntry> getEntries() {
        return Collections.unmodifiableList(this.entries);
    }

    public long getTotal() {
        return this.total;
    }


    public int getPages(int size) {
        return (int) Math.max(1L, (this.total + size - 1L) / size);
    }
}
