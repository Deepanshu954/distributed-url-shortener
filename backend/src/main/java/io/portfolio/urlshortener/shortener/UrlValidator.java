package io.portfolio.urlshortener.shortener;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Checks long URLs and custom aliases (ADR-011). A destination must be an http(s) URL on a
 * public host: no loopback, private or link-local address, no single-word local name, no user
 * info ({@code https://google.com@evil.example}), and not this service itself (a redirect loop).
 * Names are not resolved: the service never fetches the URL, it only hands it to browsers.
 */
@Component
public class UrlValidator {

    public static final int MAX_URL_LENGTH = 8192;

    private static final Pattern ALIAS_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{4,30}$");

    static final Set<String> RESERVED_ALIASES = Set.of(
            // Paths of the API, the server and the web app: a short link there would not work.
            "api", "auth", "actuator", "swagger-ui", "swagger", "metrics", "health", "admin", "v3",
            "error", "assets", "dashboard", "links", "learn", "shorten", "study",
            // Short links share the site's address, so a stranger's link must not pass for one of its pages.
            "about", "account", "blog", "contact", "home", "login", "portfolio", "projects", "resume",
            "signin", "signup", "support");

    private static final Pattern IPV4_PATTERN =
            Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");

    private final Set<String> ownHosts;
    private final SafeBrowsingClient safeBrowsing;

    /** Without an own host and without Safe Browsing (tests). */
    public UrlValidator() {
        this("", Set.of(), null);
    }

    @Autowired
    public UrlValidator(@Value("${app.base-url:}") String baseUrl,
                        @Value("${app.other-hosts:}") Set<String> otherHosts,
                        SafeBrowsingClient safeBrowsing) {
        Set<String> hosts = new HashSet<>(otherHosts);
        String host = baseUrl.isBlank() ? null : URI.create(baseUrl).getHost();
        if (host != null) {
            hosts.add(host);
            hosts.add("www." + host);
        }
        this.ownHosts = hosts.stream().map(h -> h.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
        this.safeBrowsing = safeBrowsing;
    }

    /** @throws ValidationException when the URL violates any rule */
    public void validateUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new ValidationException("longUrl is required");
        }
        if (url.length() > MAX_URL_LENGTH) {
            throw new ValidationException("longUrl exceeds maximum length of " + MAX_URL_LENGTH);
        }
        for (int i = 0; i < url.length(); i++) {
            char c = url.charAt(i);
            if (c <= 0x20 || c == 0x7f) {
                throw new ValidationException("longUrl must not contain whitespace or control characters");
            }
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new ValidationException("longUrl is not a valid URL");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw new ValidationException("longUrl must use http or https");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new ValidationException("longUrl must have a valid host");
        }
        if (uri.getRawUserInfo() != null) {
            throw new ValidationException("longUrl must not contain a user name");
        }
        host = host.toLowerCase(Locale.ROOT);
        if (ownHosts.contains(host)) {
            throw new ValidationException("longUrl must not point back to this service");
        }
        if (isForbiddenHost(host)) {
            throw new ValidationException("longUrl host is not allowed");
        }
        if (safeBrowsing != null && safeBrowsing.isDangerous(url)) {
            throw new ValidationException("longUrl is on a list of dangerous sites");
        }
    }

    /** @throws ValidationException when the alias violates charset/length/reserved-word rules */
    public void validateAlias(String alias) {
        if (alias == null || !ALIAS_PATTERN.matcher(alias).matches()) {
            throw new ValidationException(
                    "customAlias must match [a-zA-Z0-9_-] and be 4-30 characters long");
        }
        if (RESERVED_ALIASES.contains(alias.toLowerCase(Locale.ROOT))) {
            throw new ValidationException("customAlias is reserved");
        }
    }

    /** @param h lower-case host as {@link URI#getHost} returns it */
    private static boolean isForbiddenHost(String h) {
        if (h.startsWith("[") && h.endsWith("]")) { // URI keeps brackets on IPv6 literals
            return isForbiddenAddress(h.substring(1, h.length() - 1));
        }
        Matcher ipv4 = IPV4_PATTERN.matcher(h);
        if (ipv4.matches()) {
            for (int octet = 1; octet <= 4; octet++) {
                if (Integer.parseInt(ipv4.group(octet)) > 255) {
                    return true; // malformed; must not reach InetAddress, which would look it up as a name
                }
            }
            return isForbiddenAddress(h);
        }
        return h.equals("localhost") || h.endsWith(".localhost")
                || !h.contains(".")                  // local names such as "metadata" or "internal-db"
                || h.startsWith(".") || h.endsWith(".") || h.contains("..");
    }

    /** @param literal an IPv4 or IPv6 literal, so this never performs a DNS lookup */
    private static boolean isForbiddenAddress(String literal) {
        InetAddress address;
        try {
            address = InetAddress.getByName(literal);
        } catch (UnknownHostException e) {
            return true; // malformed
        }
        if (address.isLoopbackAddress() || address.isAnyLocalAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return true;
        }
        byte[] b = address.getAddress();
        int first = b[0] & 0xff;
        int second = b[1] & 0xff;
        if (address instanceof Inet4Address) { // also IPv4-mapped IPv6, which Java unwraps
            return first == 0                                       // 0.0.0.0/8 "this network"
                    || (first == 100 && second >= 64 && second < 128) // 100.64.0.0/10 carrier NAT
                    || first >= 240;                                // reserved and broadcast
        }
        return (first & 0xfe) == 0xfc;                              // fc00::/7 unique local
    }
}
