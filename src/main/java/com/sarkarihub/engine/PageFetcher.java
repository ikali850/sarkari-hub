package com.sarkarihub.engine;

import com.sarkarihub.config.AppProperties;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Component;

/** Polite HTTP fetcher: robots.txt, timeouts, retries, delay between requests, manual redirects with SSRF checks. */
@Component
public class PageFetcher {
    private record Robots(List<String> disallow, long at) {}

    private final AppProperties props;
    private final Map<String, Robots> robots = new ConcurrentHashMap<>();

    public PageFetcher(AppProperties props) { this.props = props; }

    public Document html(String url) throws IOException { return get(url).parse(); }

    public byte[] bytes(String url) throws IOException { return get(url).bodyAsBytes(); }

    public Connection.Response get(String url) throws IOException {
        AppProperties.Engine e = props.getEngine();
        String cur = url;
        for (int hop = 0; hop <= 3; hop++) {
            UrlGuard.assertPublicHttp(cur);
            if (e.isRespectRobots()) checkRobots(cur);
            Connection.Response r = null;
            IOException last = null;
            for (int i = 0; i <= e.getRetries(); i++) {
                try {
                    r = Jsoup.connect(cur).userAgent(e.getUserAgent()).timeout(e.getTimeoutMs()).followRedirects(false)
                        .ignoreHttpErrors(true).ignoreContentType(true).maxBodySize(8_000_000).execute();
                    last = null;
                    break;
                } catch (IOException ex) { last = ex; sleep(1000L * (i + 1)); }
            }
            if (last != null) throw last;
            int sc = r.statusCode();
            if (sc >= 300 && sc < 400 && r.hasHeader("Location")) { cur = new URL(new URL(cur), r.header("Location")).toString(); continue; }
            if (sc >= 400) throw new IOException("HTTP " + sc);
            sleep(e.getRequestDelayMs());
            return r;
        }
        throw new IOException("Too many redirects");
    }

    private void checkRobots(String url) throws IOException {
        URI u = URI.create(url);
        String host = u.getScheme() + "://" + u.getHost() + (u.getPort() > 0 ? ":" + u.getPort() : "");
        Robots c = robots.get(host);
        if (c == null || System.currentTimeMillis() - c.at() > 12 * 3600_000L) {
            List<String> dis = new ArrayList<>();
            try {
                Connection.Response r = Jsoup.connect(host + "/robots.txt").userAgent(props.getEngine().getUserAgent()).timeout(8000)
                    .ignoreHttpErrors(true).ignoreContentType(true).followRedirects(true).execute();
                if (r.statusCode() == 200) {
                    boolean applies = false;
                    for (String line : r.body().split("\\R")) {
                        String l = line.strip();
                        int h = l.indexOf('#');
                        if (h >= 0) l = l.substring(0, h).strip();
                        String low = l.toLowerCase();
                        if (low.startsWith("user-agent:")) applies = l.substring(11).strip().equals("*");
                        else if (applies && low.startsWith("disallow:")) { String p = l.substring(9).strip(); if (!p.isEmpty()) dis.add(p); }
                    }
                }
            } catch (IOException ignored) { /* no robots file: allowed */ }
            c = new Robots(dis, System.currentTimeMillis());
            robots.put(host, c);
        }
        String path = u.getRawPath() == null || u.getRawPath().isEmpty() ? "/" : u.getRawPath();
        for (String p : c.disallow()) if (path.startsWith(p)) throw new IOException("Blocked by robots.txt");
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
    }
}
