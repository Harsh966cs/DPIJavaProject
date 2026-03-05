package com.dpi.model;

/**
 * Represents a parsed packet with extracted protocol fields
 */
public class ParsedPacket {
    private byte[] data;
    private int length;
    public String srcMac;
    public String dstMac;
    public String srcIp;
    public String dstIp;
    public int srcPort;
    public int dstPort;
    public int protocol;           // 6 = TCP, 17 = UDP
    public boolean hasTcp;
    public boolean hasUdp;
    public int payloadOffset;
    public int payloadLength;
    public byte[] payload;

    public ParsedPacket(byte[] data, int length) {
        this.data = data;
        this.length = length;
        this.srcPort = 0;
        this.dstPort = 0;
        this.protocol = 0;
        this.hasTcp = false;
        this.hasUdp = false;
        this.payloadOffset = 0;
        this.payloadLength = 0;
        this.payload = new byte[0];
    }

    public byte[] getData() {
        return data;
    }

    public int getLength() {
        return length;
    }

    public void setPayload(byte[] payload, int offset, int length) {
        this.payloadOffset = offset;
        this.payloadLength = length;
        this.payload = new byte[length];
        if (length > 0 && offset + length <= data.length) {
            System.arraycopy(data, offset, this.payload, 0, length);
        }
    }

    @Override
    public String toString() {
        return String.format("ParsedPacket{%s:%d -> %s:%d, protocol=%d, payloadLen=%d}",
                srcIp, srcPort, dstIp, dstPort, protocol, payloadLength);
    }
}
