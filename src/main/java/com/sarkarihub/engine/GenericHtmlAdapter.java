package com.sarkarihub.engine;

import com.sarkarihub.config.AppProperties;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/** Default adapter: reads the links of an HTML page that match a CSS selector (default: every link). */
@Component
public class GenericHtmlAdapter implements SourceAdapter {
    private static final Pattern DATE = Pattern.compile("\\b(\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{2,4}|\\d{1,2}\\s+[A-Za-z]{3,9}\\s+\\d{4})\\b");
    private final PageFetcher fetcher;
    private final AppProperties props;

    public GenericHtmlAdapter(PageFetcher fetcher, AppProperties props) { this.fetcher = fetcher; this.props = props; }

    @Override public String type() { return "GENERIC_HTML"; }

    @Override
    public List<FoundItem> fetch(String url, String itemSelector) throws IOException {
        Document d = fetcher.html(url);
        String sel = itemSelector == null || itemSelector.isBlank() ? "a[href]" : itemSelector;
        Map<String, FoundItem> out = new LinkedHashMap<>();
        for (Element el : d.select(sel)) {
            Element a = "a".equals(el.tagName()) ? el : el.selectFirst("a[href]");
            if (a == null) continue;
            String href = a.absUrl("href");
            if (href.isBlank() || !href.startsWith("http")) continue;
            String title = a.text().strip();
            if (title.isEmpty()) title = a.attr("title").strip();
            if (title.length() < 6) continue;
            Element row = a.parent();
            Matcher m = DATE.matcher(row == null ? "" : row.text());
            out.putIfAbsent(href, new FoundItem(title, href, m.find() ? m.group(1) : "", href.toLowerCase().contains(".pdf")));
            if (out.size() >= props.getEngine().getMaxItemsPerPage()) break;
        }
        return new ArrayList<>(out.values());
    }
}
