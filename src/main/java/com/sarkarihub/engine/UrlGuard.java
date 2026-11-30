package com.sarkarihub.engine;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;

/** Protects against SSRF: only public http(s) addresses may be fetched. */
public final class UrlGuard {
    private UrlGuard() {}

    public static void assertPublicHttp(String url) throws IOException {
        URI u;
        try { u = new URI(url); } catch (URISyntaxException e) { throw new IOException("Invalid URL"); }
        String s = u.getScheme();
        if (s == null || !(s.equalsIgnoreCase("http") || s.equalsIgnoreCase("https")) || u.getHost() == null)
            throw new IOException("Only http and https URLs are allowed");
        for (InetAddress a : InetAddress.getAllByName(u.getHost())) {
            if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress() || a.isMulticastAddress())
                throw new IOException("Blocked: address is not public");
        }
    }
}
