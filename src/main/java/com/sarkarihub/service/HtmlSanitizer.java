package com.sarkarihub.service;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

/** Cleans rich text before it is saved. Removes scripts, event handlers and unsafe links. */
@Component
public class HtmlSanitizer {
    private static final Safelist LIST = Safelist.relaxed()
        .addTags("h4", "hr")
        .addEnforcedAttribute("a", "rel", "noopener noreferrer")
        .addEnforcedAttribute("a", "target", "_blank");

    public String clean(String html) {
        if (html == null || html.isBlank()) return "";
        return Jsoup.clean(html, "", LIST, new Document.OutputSettings().prettyPrint(false));
    }

    public String text(String html) { return html == null ? "" : Jsoup.parse(html).text(); }
}
