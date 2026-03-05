package com.dpi.core;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Writes packets to PCAP files
 */
public class PcapWriter {
    private DataOutputStream out;
    private boolean isOpen;

    public boolean open(String filename) {
        try {
            out = new DataOutputStream(new FileOutputStream(filename));
            
            // Write PCAP global header
            ByteBuffer bb = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
            bb.putInt(0xa1b2c3d4);  // Magic number
            bb.putShort((short) 2);  // Version major
            bb.putShort((short) 4);  // Version minor
            bb.putInt(65535);        // Snaplen
            bb.putInt(1);            // Network (Ethernet)

            out.write(bb.array());
            isOpen = true;
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean writePacket(byte[] data, long timestamp) {
        if (!isOpen || out == null) {
            return false;
        }

        try {
            long tsSec = timestamp / 1000;
            long tsUsec = (timestamp % 1000) * 1000;

            // Write packet header
            ByteBuffer bb = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);
            bb.putInt((int) tsSec);
            bb.putInt((int) tsUsec);
            bb.putInt(data.length);  // Included length
            bb.putInt(data.length);  // Original length

            out.write(bb.array());
            out.write(data);
            out.flush();

            return true;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    public void close() {
        try {
            if (out != null) {
                out.close();
                isOpen = false;
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public boolean isOpen() {
        return isOpen;
    }
}
