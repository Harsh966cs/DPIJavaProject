package com.dpi.extraction;

import com.dpi.model.AppType;
import java.util.Optional;

/**
 * Extracts SNI (Server Name Indication) from TLS Client Hello packets
 */
public class SNIExtractor {
    private static final int TLS_HANDSHAKE_TYPE = 0x16;
    private static final int TLS_CLIENT_HELLO = 0x01;
    private static final int SNI_EXTENSION_TYPE = 0x0000;

    /**
     * Extract SNI from TLS Client Hello
     */
    public static Optional<String> extract(byte[] payload, int length) {
        if (payload == null || length < 44) {
            return Optional.empty();
        }

        // Check TLS record header
        if ((payload[0] & 0xFF) != TLS_HANDSHAKE_TYPE) {
            return Optional.empty();
        }

        // Check for Client Hello
        if ((payload[5] & 0xFF) != TLS_CLIENT_HELLO) {
            return Optional.empty();
        }

        try {
            return extractSNIFromClientHello(payload, length);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static Optional<String> extractSNIFromClientHello(byte[] data, int length) {
        int offset = 43;  // Skip to session ID length

        if (offset >= length) return Optional.empty();

        // Skip Session ID
        int sessionLen = data[offset] & 0xFF;
        offset += 1 + sessionLen;

        if (offset + 2 > length) return Optional.empty();

        // Skip Cipher Suites
        int cipherLen = readUint16BE(data, offset);
        offset += 2 + cipherLen;

        if (offset >= length) return Optional.empty();

        // Skip Compression Methods
        int compLen = data[offset] & 0xFF;
        offset += 1 + compLen;

        if (offset + 2 > length) return Optional.empty();

        // Read Extensions Length
        int extLen = readUint16BE(data, offset);
        offset += 2;

        // Search for SNI extension
        int extEnd = offset + extLen;
        while (offset + 4 <= extEnd && offset < length) {
            int extType = readUint16BE(data, offset);
            int extDataLen = readUint16BE(data, offset + 2);
            offset += 4;

            if (extType == SNI_EXTENSION_TYPE) {
                // Parse SNI structure
                if (offset + 5 > length) return Optional.empty();
                int sniLen = readUint16BE(data, offset + 3);
                if (offset + 5 + sniLen > length) return Optional.empty();

                String sni = new String(data, offset + 5, sniLen);
                return Optional.of(sni);
            }

            offset += extDataLen;
        }

        return Optional.empty();
    }

    /**
     * Extract Host header from HTTP request
     */
    public static Optional<String> extractHTTPHost(byte[] payload, int length) {
        if (payload == null || length < 10) {
            return Optional.empty();
        }

        String data = new String(payload, 0, Math.min(length, 2000));

        // Look for "Host: " header
        int hostIdx = data.indexOf("Host: ");
        if (hostIdx == -1) {
            hostIdx = data.indexOf("host: ");
        }

        if (hostIdx != -1) {
            int endIdx = data.indexOf("\r\n", hostIdx);
            if (endIdx == -1) {
                endIdx = data.indexOf("\n", hostIdx);
            }
            if (endIdx != -1) {
                String host = data.substring(hostIdx + 6, endIdx).trim();
                if (host.contains(":")) {
                    host = host.substring(0, host.indexOf(":"));
                }
                return Optional.of(host);
            }
        }

        return Optional.empty();
    }

    private static int readUint16BE(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }

    /**
     * Map SNI/hostname to application type
     */
    public static AppType sniToAppType(String sni) {
        if (sni == null) {
            return AppType.UNKNOWN;
        }

        String lowerSni = sni.toLowerCase();

        if (lowerSni.contains("youtube") || lowerSni.contains("youtu.be")) {
            return AppType.YOUTUBE;
        }
        if (lowerSni.contains("facebook") || lowerSni.contains("fb.com")) {
            return AppType.FACEBOOK;
        }
        if (lowerSni.contains("twitter") || lowerSni.contains("x.com")) {
            return AppType.TWITTER;
        }
        if (lowerSni.contains("instagram") || lowerSni.contains("igcdn")) {
            return AppType.INSTAGRAM;
        }
        if (lowerSni.contains("tiktok") || lowerSni.contains("douyin")) {
            return AppType.TIKTOK;
        }
        if (lowerSni.contains("github")) {
            return AppType.GITHUB;
        }
        if (lowerSni.contains("twitch")) {
            return AppType.TWITCH;
        }
        if (lowerSni.contains("netflix")) {
            return AppType.NETFLIX;
        }
        if (lowerSni.contains("google") || lowerSni.contains("googleapis")) {
            return AppType.GOOGLE;
        }
        if (lowerSni.contains("amazonaws") || lowerSni.contains("aws")) {
            return AppType.AWS;
        }

        return AppType.HTTPS;
    }
}
