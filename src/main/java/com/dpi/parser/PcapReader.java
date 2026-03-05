package com.dpi.parser;

import com.dpi.model.RawPacket;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Reads network packets from PCAP files
 */
public class PcapReader {
    private static final int PCAP_MAGIC = 0xa1b2c3d4;
    private RandomAccessFile file;
    private boolean isValid;

    public boolean open(String filename) throws IOException {
        try {
            file = new RandomAccessFile(filename, "r");
            
            // Read and validate PCAP global header
            byte[] headerBytes = new byte[24];
            int read = file.read(headerBytes);
            if (read != 24) {
                return false;
            }

            ByteBuffer bb = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN);
            int magic = bb.getInt();

            if (magic != PCAP_MAGIC) {
                // Try big-endian
                bb.order(ByteOrder.BIG_ENDIAN);
                bb.rewind();
                magic = bb.getInt();
                if (magic != PCAP_MAGIC) {
                    return false;
                }
            }

            isValid = true;
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Read next packet from PCAP file
     */
    public RawPacket readNextPacket() throws IOException {
        if (!isValid || file == null) {
            return null;
        }

        // Read packet header (16 bytes)
        byte[] headerBytes = new byte[16];
        int read = file.read(headerBytes);
        if (read != 16) {
            return null;
        }

        ByteBuffer bb = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN);
        int tsSec = bb.getInt();
        int tsUsec = bb.getInt();
        int inclLen = bb.getInt();
        int origLen = bb.getInt();

        long timestamp = tsSec * 1000L + tsUsec / 1000L;

        // Read packet data
        if (inclLen > 65535) {  // Sanity check
            return null;
        }

        byte[] packetData = new byte[inclLen];
        read = file.read(packetData);
        if (read != inclLen) {
            return null;
        }

        return new RawPacket(timestamp, packetData, inclLen);
    }

    public void close() {
        try {
            if (file != null) {
                file.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public boolean isValid() {
        return isValid;
    }
}
