package com.dpi.model;

/**
 * Represents a raw packet read from PCAP file
 */
public class RawPacket {
    private final long timestamp;    // Packet timestamp
    private final byte[] data;       // Raw packet bytes
    private final int length;        // Packet length

    public RawPacket(long timestamp, byte[] data, int length) {
        this.timestamp = timestamp;
        this.data = data.clone();
        this.length = length;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public byte[] getData() {
        return data;
    }

    public int getLength() {
        return length;
    }

    public byte getByte(int offset) {
        if (offset < 0 || offset >= length) {
            return 0;
        }
        return data[offset];
    }

    public int getUnsignedByte(int offset) {
        return getByte(offset) & 0xFF;
    }
}
