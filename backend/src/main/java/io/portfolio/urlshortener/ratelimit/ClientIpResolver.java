package io.portfolio.urlshortener.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.regex.Pattern;

/**
 * Works out which client a request comes from, for per-client rate limiting.
 *
 * <p>Which header can be believed depends on the proxies in front of the app,
 * so it is configured with {@code ratelimit.client-ip.trusted-proxies}:
 * <ul>
 *   <li>{@code 0} (default): our own nginx sits in front and sets
 *       {@code X-Real-IP}; failing that, the first {@code X-Forwarded-For}
 *       entry, then the socket address. Right for the Docker Compose stack.</li>
 *   <li>{@code N > 0}: the app sits behind N proxies that each append to
 *       {@code X-Forwarded-For} (a PaaS edge such as Render's). The client is
 *       the Nth entry from the right. Entries to its left were written by the
 *       client and can be forged, so they are ignored, as is {@code X-Real-IP}.
 *       With fewer than N entries the socket address is used.</li>
 * </ul>
 */
@Component
public class ClientIpResolver {

    private static final Logger log = LoggerFactory.getLogger(ClientIpResolver.class);

    static final String X_REAL_IP = "X-Real-IP";
    static final String X_FORWARDED_FOR = "X-Forwarded-For";

    private static final Pattern SAFE_IP = Pattern.compile("^[0-9a-fA-F:.]{1,45}$");
    private static final String UNKNOWN = "unknown";

    private final int trustedProxies;

    public ClientIpResolver(@Value("${ratelimit.client-ip.trusted-proxies:0}") int trustedProxies) {
        if (trustedProxies < 0) {
            throw new IllegalArgumentException("trusted-proxies must be >= 0, got " + trustedProxies);
        }
        this.trustedProxies = trustedProxies;
    }

    /** @return the client's IP address, or {@code "unknown"} if none is usable. */
    public String resolve(HttpServletRequest request) {
        String xff = request.getHeader(X_FORWARDED_FOR);
        if (log.isDebugEnabled()) {
            log.debug("client ip inputs: X-Forwarded-For=[{}] X-Real-IP=[{}] remoteAddr=[{}]",
                    xff, request.getHeader(X_REAL_IP), request.getRemoteAddr());
        }
        String ip = trustedProxies == 0
                ? firstSafe(request.getHeader(X_REAL_IP), firstEntry(xff), request.getRemoteAddr())
                : firstSafe(entryFromRight(xff, trustedProxies), request.getRemoteAddr());
        return ip == null ? UNKNOWN : clientOf(ip);
    }

    /**
     * One IPv6 customer usually gets a whole /64 network and can pick any address in it, so IPv6
     * clients are identified by that network; otherwise every request could use a fresh limit.
     */
    private static String clientOf(String ip) {
        if (!ip.contains(":")) {
            return ip;
        }
        try {
            byte[] b = InetAddress.getByName(ip).getAddress(); // a literal: no DNS lookup
            if (b.length == 4) {
                return InetAddress.getByAddress(b).getHostAddress(); // ::ffff:203.0.113.7
            }
            return String.format("%02x%02x:%02x%02x:%02x%02x:%02x%02x::/64", b[0], b[1], b[2], b[3], b[4], b[5], b[6], b[7]);
        } catch (UnknownHostException e) {
            return UNKNOWN;
        }
    }

    private static String firstEntry(String xff) {
        if (xff == null) return null;
        int comma = xff.indexOf(',');
        return comma < 0 ? xff : xff.substring(0, comma);
    }

    /** @param position 1 = rightmost entry. */
    private static String entryFromRight(String xff, int position) {
        if (xff == null || xff.isBlank()) return null;
        String[] entries = xff.split(",");
        int index = entries.length - position;
        return index < 0 ? null : entries[index];
    }

    /** @return the first candidate that looks like an IP address, or {@code null}. */
    private static String firstSafe(String... candidates) {
        for (String candidate : candidates) {
            if (candidate == null) continue;
            String clean = candidate.trim();
            if (SAFE_IP.matcher(clean).matches()) {
                return clean;
            }
        }
        return null;
    }
}
