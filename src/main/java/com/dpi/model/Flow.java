package com.dpi.model;

/**
 * Represents a network flow with its state and classification
 */
public class Flow {
    private final FiveTuple tuple;
    private String sni;              // Server Name Indication (e.g., "www.youtube.com")
    private AppType appType;         // Classified application
    private boolean blocked;         // Whether this flow is blocked
    private long packetCount;        // Number of packets in this flow
    private long byteCount;          // Total bytes in this flow
    private long firstSeen;          // Timestamp of first packet
    private long lastSeen;           // Timestamp of last packet

    public Flow(FiveTuple tuple) {
        this.tuple = tuple;
        this.sni = null;
        this.appType = AppType.UNKNOWN;
        this.blocked = false;
        this.packetCount = 0;
        this.byteCount = 0;
        this.firstSeen = System.currentTimeMillis();
        this.lastSeen = System.currentTimeMillis();
    }

    public FiveTuple getTuple() {
        return tuple;
    }

    public String getSni() {
        return sni;
    }

    public void setSni(String sni) {
        this.sni = sni;
    }

    public AppType getAppType() {
        return appType;
    }

    public void setAppType(AppType appType) {
        this.appType = appType;
    }

    public boolean isBlocked() {
        return blocked;
    }

    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    public long getPacketCount() {
        return packetCount;
    }

    public void incrementPacketCount() {
        this.packetCount++;
    }

    public long getByteCount() {
        return byteCount;
    }

    public void addBytes(long bytes) {
        this.byteCount += bytes;
    }

    public long getFirstSeen() {
        return firstSeen;
    }

    public long getLastSeen() {
        return lastSeen;
    }

    public void updateLastSeen() {
        this.lastSeen = System.currentTimeMillis();
    }

    @Override
    public String toString() {
        return String.format("Flow{%s, app=%s, sni=%s, blocked=%s}",
                tuple, appType, sni, blocked);
    }
}
