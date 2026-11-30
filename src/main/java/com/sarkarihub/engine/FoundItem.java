package com.sarkarihub.engine;

/** One link read from a page. */
public record FoundItem(String title, String url, String dateText, boolean pdf) { }
