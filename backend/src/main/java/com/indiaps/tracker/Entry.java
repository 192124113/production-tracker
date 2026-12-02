package com.indiaps.tracker;

/** One hourly production record. Public fields keep Gson (de)serialisation trivial. */
public class Entry {
    public String entryId;
    public String machineId;
    public String shiftDate;   // yyyy-MM-dd
    public Integer hour;       // 0..23
    public Integer producedQty;
    public Integer rejectedQty;
}
