package com.dpi.model;

import java.net.InetAddress;
import java.util.Objects;

/**
 * Represents the 5-tuple uniquely identifying a network connection:
 * (source IP, destination IP, source port, destination port, protocol)
 */
public class FiveTuple {
    private final long srcIp;      // 32-bit IPv4 as long
    private final long dstIp;      // 32-bit IPv4 as long
    private final int srcPort;     // 16-bit port
    private final int dstPort;     // 16-bit port
    private final int protocol;    // 6 = TCP, 17 = UDP

    public FiveTuple(long srcIp, long dstIp, int srcPort, int dstPort, int protocol) {
        this.srcIp = srcIp;
        this.dstIp = dstIp;
        this.srcPort = srcPort;
        this.dstPort = dstPort;
        this.protocol = protocol;
    }

    public long getSrcIp() {
        return srcIp;
    }

    public long getDstIp() {
        return dstIp;
    }

    public int getSrcPort() {
        return srcPort;
    }

    public int getDstPort() {
        return dstPort;
    }

    public int getProtocol() {
        return protocol;
    }

    public String getSrcIpStr() {
        return ipToString(srcIp);
    }

    public String getDstIpStr() {
        return ipToString(dstIp);
    }

    public static String ipToString(long ip) {
        return String.format("%d.%d.%d.%d",
                (ip >> 24) & 0xFF,
                (ip >> 16) & 0xFF,
                (ip >> 8) & 0xFF,
                ip & 0xFF);
    }

    public static long ipToLong(String ipStr) {
        String[] parts = ipStr.split("\\.");
        long result = 0;
        for (String part : parts) {
            result = (result << 8) | Integer.parseInt(part);
        }
        return result;
    }

    public String getProtocolName() {
        return protocol == 6 ? "TCP" : protocol == 17 ? "UDP" : "Other";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FiveTuple fiveTuple = (FiveTuple) o;
        return srcIp == fiveTuple.srcIp &&
                dstIp == fiveTuple.dstIp &&
                srcPort == fiveTuple.srcPort &&
                dstPort == fiveTuple.dstPort &&
                protocol == fiveTuple.protocol;
    }

    @Override
    public int hashCode() {
        return Objects.hash(srcIp, dstIp, srcPort, dstPort, protocol);
    }

    @Override
    public String toString() {
        return String.format("%s:%d -> %s:%d (%s)",
                getSrcIpStr(), srcPort,
                getDstIpStr(), dstPort,
                getProtocolName());
    }
}
