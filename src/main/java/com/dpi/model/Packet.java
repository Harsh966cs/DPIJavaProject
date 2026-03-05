package com.dpi.model;

/**
 * Represents a processed packet ready for engine processing
 */
public class Packet {
    private final FiveTuple tuple;
    private final byte[] data;
    private final long timestamp;
    private byte[] payload;

    public Packet(FiveTuple tuple, byte[] data, long timestamp) {
        this.tuple = tuple;
        this.data = data.clone();
        this.timestamp = timestamp;
        this.payload = new byte[0];
    }

    public FiveTuple getTuple() {
        return tuple;
    }

    public byte[] getData() {
        return data;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public byte[] getPayload() {
        return payload;
    }

    public void setPayload(byte[] payload) {
        this.payload = payload.clone();
    }

    public int getLength() {
        return data.length;
    }

    @Override
    public String toString() {
        return String.format("Packet{%s, len=%d, ts=%d}", tuple, data.length, timestamp);
    }
}
