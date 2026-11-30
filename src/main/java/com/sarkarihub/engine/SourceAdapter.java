package com.sarkarihub.engine;

import java.io.IOException;
import java.util.List;

/**
 * Reads a page and returns its links. This is the main place to improve scanning later.
 * Write another adapter (RSS, JSON API, a site specific parser, a headless browser) as a Spring @Component with a new type()
 * and select it per source with the "adapterType" field on the organization source screen.
 */
public interface SourceAdapter {
    String type();
    List<FoundItem> fetch(String url, String itemSelector) throws IOException;
}
