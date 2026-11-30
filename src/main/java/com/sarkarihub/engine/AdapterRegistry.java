package com.sarkarihub.engine;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class AdapterRegistry {
    private final Map<String, SourceAdapter> byType = new HashMap<>();

    public AdapterRegistry(List<SourceAdapter> adapters) { for (SourceAdapter a : adapters) byType.put(a.type(), a); }

    public SourceAdapter get(String type) { return byType.getOrDefault(type == null ? "" : type, byType.get("GENERIC_HTML")); }

    public java.util.Set<String> types() { return byType.keySet(); }
}
