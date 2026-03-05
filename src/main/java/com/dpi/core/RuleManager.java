package com.dpi.core;

import com.dpi.model.AppType;
import com.dpi.model.FiveTuple;
import java.util.*;

/**
 * Manages blocking rules for DPI enforcement
 */
public class RuleManager {
    private final Set<Long> blockedIps;
    private final Set<AppType> blockedApps;
    private final Set<String> blockedDomains;
    private final Object lock = new Object();

    public RuleManager() {
        this.blockedIps = Collections.synchronizedSet(new HashSet<>());
        this.blockedApps = Collections.synchronizedSet(new HashSet<>());
        this.blockedDomains = Collections.synchronizedSet(new HashSet<>());
    }

    public void blockIP(String ipStr) {
        long ip = FiveTuple.ipToLong(ipStr);
        blockedIps.add(ip);
        System.out.println("[Rules] Blocked IP: " + ipStr);
    }

    public void blockApp(AppType app) {
        blockedApps.add(app);
        System.out.println("[Rules] Blocked app: " + app);
    }

    public void blockDomain(String domain) {
        blockedDomains.add(domain.toLowerCase());
        System.out.println("[Rules] Blocked domain: " + domain);
    }

    public boolean isBlocked(long srcIp, AppType appType, String sni) {
        synchronized (lock) {
            // Check IP
            if (blockedIps.contains(srcIp)) {
                return true;
            }

            // Check app type
            if (blockedApps.contains(appType)) {
                return true;
            }

            // Check domain (substring match)
            if (sni != null) {
                String lowerSni = sni.toLowerCase();
                for (String domain : blockedDomains) {
                    if (lowerSni.contains(domain)) {
                        return true;
                    }
                }
            }

            return false;
        }
    }

    public Set<Long> getBlockedIps() {
        return new HashSet<>(blockedIps);
    }

    public Set<AppType> getBlockedApps() {
        return new HashSet<>(blockedApps);
    }

    public Set<String> getBlockedDomains() {
        return new HashSet<>(blockedDomains);
    }
}
