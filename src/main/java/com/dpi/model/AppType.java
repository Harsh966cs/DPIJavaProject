package com.dpi.model;

/**
 * Enum representing different application types identified by DPI
 */
public enum AppType {
    UNKNOWN("Unknown"),
    HTTP("HTTP"),
    HTTPS("HTTPS"),
    DNS("DNS"),
    GOOGLE("Google"),
    YOUTUBE("YouTube"),
    FACEBOOK("Facebook"),
    TWITTER("Twitter"),
    INSTAGRAM("Instagram"),
    TIKTOK("TikTok"),
    GITHUB("GitHub"),
    TWITCH("Twitch"),
    NETFLIX("Netflix"),
    AWS("AWS");

    private final String displayName;

    AppType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
