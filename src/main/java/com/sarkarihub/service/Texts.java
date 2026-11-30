package com.sarkarihub.service;

import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/** Small text helpers: slugs, normalization, similarity, hashing. */
public final class Texts {
    private Texts() {}

    public static String slugify(String s) {
        String x = s == null ? "" : s.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        return x.isEmpty() ? "post" : x;
    }

    public static String uniqueSlug(String base, Predicate<String> exists) {
        String b = slugify(base), x = b;
        int i = 2;
        while (exists.test(x)) x = b + "-" + i++;
        return x;
    }

    public static String norm(String s) {
        return s == null ? "" : s.toLowerCase().replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }

    public static Set<String> tokens(String s) {
        Set<String> t = new HashSet<>();
        for (String w : norm(s).split(" ")) if (!w.isEmpty()) t.add(w);
        return t;
    }

    /** Jaccard similarity of word sets, 0..1. */
    public static double similarity(String a, String b) {
        Set<String> x = tokens(a), y = tokens(b);
        if (x.isEmpty() || y.isEmpty()) return 0;
        Set<String> inter = new HashSet<>(x);
        inter.retainAll(y);
        return inter.size() / (double) (x.size() + y.size() - inter.size());
    }

    public static String sha256(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    public static String sha256(byte[] data) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    public static String cut(String s, int max) { return s == null ? null : (s.length() <= max ? s : s.substring(0, max)); }
}
