package com.dpi.parser;

import com.dpi.model.RawPacket;
import com.dpi.model.ParsedPacket;
import com.dpi.model.FiveTuple;

/**
 * Parses network protocols from raw packet bytes
 */
public class PacketParser {
    private static final int ETHERNET_HEADER_SIZE = 14;
    private static final int IP_HEADER_MIN_SIZE = 20;
    private static final int TCP_HEADER_MIN_SIZE = 20;
    private static final int UDP_HEADER_SIZE = 8;

    public static FiveTuple parse(RawPacket raw) {
        ParsedPacket parsed = new ParsedPacket(raw.getData(), raw.getLength());
        parsePacket(parsed);

        if (parsed.srcIp != null && parsed.dstIp != null) {
            return new FiveTuple(
                    FiveTuple.ipToLong(parsed.srcIp),
                    FiveTuple.ipToLong(parsed.dstIp),
                    parsed.srcPort,
                    parsed.dstPort,
                    parsed.protocol
            );
        }
        return null;
    }

    public static ParsedPacket parsePacket(RawPacket raw) {
        ParsedPacket parsed = new ParsedPacket(raw.getData(), raw.getLength());
        parsePacket(parsed);
        return parsed;
    }

    private static void parsePacket(ParsedPacket parsed) {
        byte[] data = parsed.getData();
        int length = parsed.getLength();

        // Parse Ethernet header
        if (!parseEthernet(data, length, parsed)) {
            return;
        }

        // Parse IPv4 header
        if (!parseIPv4(data, length, parsed)) {
            return;
        }

        // Parse TCP or UDP
        if (parsed.protocol == 6) {
            parseTCP(data, length, parsed);
        } else if (parsed.protocol == 17) {
            parseUDP(data, length, parsed);
        }
    }

    private static boolean parseEthernet(byte[] data, int length, ParsedPacket parsed) {
        if (length < ETHERNET_HEADER_SIZE) {
            return false;
        }

        // Extract source and destination MAC
        parsed.dstMac = formatMac(data, 0);
        parsed.srcMac = formatMac(data, 6);

        // Check EtherType (should be 0x0800 for IPv4)
        int etherType = ((data[12] & 0xFF) << 8) | (data[13] & 0xFF);
        return etherType == 0x0800;
    }

    private static boolean parseIPv4(byte[] data, int length, ParsedPacket parsed) {
        if (length < ETHERNET_HEADER_SIZE + IP_HEADER_MIN_SIZE) {
            return false;
        }

        int ipOffset = ETHERNET_HEADER_SIZE;
        byte version = (byte) ((data[ipOffset] >> 4) & 0x0F);
        if (version != 4) {
            return false;
        }

        // Header length in 32-bit words
        int headerLen = (data[ipOffset] & 0x0F) * 4;

        // Extract protocol
        parsed.protocol = data[ipOffset + 9] & 0xFF;

        // Extract source and destination IP
        parsed.srcIp = formatIPv4(data, ipOffset + 12);
        parsed.dstIp = formatIPv4(data, ipOffset + 16);

        // Calculate payload offset (after IPv4 header)
        int nextOffset = ipOffset + headerLen;

        if (parsed.protocol == 6) {  // TCP
            parsed.hasTcp = true;
            if (length < nextOffset + TCP_HEADER_MIN_SIZE) {
                return false;
            }

            // Extract TCP ports
            parsed.srcPort = readUint16BE(data, nextOffset);
            parsed.dstPort = readUint16BE(data, nextOffset + 2);

            // Get TCP data offset
            int tcpDataOffset = ((data[nextOffset + 12] >> 4) & 0x0F) * 4;
            int payloadOffset = nextOffset + tcpDataOffset;
            int payloadLength = length - payloadOffset;

            if (payloadLength > 0) {
                parsed.setPayload(data, payloadOffset, payloadLength);
            }

            return true;
        } else if (parsed.protocol == 17) {  // UDP
            parsed.hasUdp = true;
            if (length < nextOffset + UDP_HEADER_SIZE) {
                return false;
            }

            // Extract UDP ports
            parsed.srcPort = readUint16BE(data, nextOffset);
            parsed.dstPort = readUint16BE(data, nextOffset + 2);

            // UDP payload starts after 8-byte header
            int payloadOffset = nextOffset + 8;
            int payloadLength = length - payloadOffset;

            if (payloadLength > 0) {
                parsed.setPayload(data, payloadOffset, payloadLength);
            }

            return true;
        }

        return false;
    }

    private static void parseTCP(byte[] data, int length, ParsedPacket parsed) {
        // TCP parsing already done in parseIPv4
    }

    private static void parseUDP(byte[] data, int length, ParsedPacket parsed) {
        // UDP parsing already done in parseIPv4
    }

    private static String formatMac(byte[] data, int offset) {
        return String.format("%02x:%02x:%02x:%02x:%02x:%02x",
                data[offset] & 0xFF,
                data[offset + 1] & 0xFF,
                data[offset + 2] & 0xFF,
                data[offset + 3] & 0xFF,
                data[offset + 4] & 0xFF,
                data[offset + 5] & 0xFF);
    }

    private static String formatIPv4(byte[] data, int offset) {
        return String.format("%d.%d.%d.%d",
                data[offset] & 0xFF,
                data[offset + 1] & 0xFF,
                data[offset + 2] & 0xFF,
                data[offset + 3] & 0xFF);
    }

    public static int readUint16BE(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }

    public static int readUint32BE(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 24) |
               ((data[offset + 1] & 0xFF) << 16) |
               ((data[offset + 2] & 0xFF) << 8) |
               (data[offset + 3] & 0xFF);
    }
}
