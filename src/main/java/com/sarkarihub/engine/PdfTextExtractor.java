package com.sarkarihub.engine;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/** Reads the text of the first pages of a PDF. Scanned PDFs return empty text (add OCR later if needed). */
@Component
public class PdfTextExtractor {
    public String firstPages(byte[] data, int maxPages) {
        try (PDDocument doc = Loader.loadPDF(data)) {
            PDFTextStripper s = new PDFTextStripper();
            s.setStartPage(1);
            s.setEndPage(Math.max(1, Math.min(maxPages, doc.getNumberOfPages())));
            String t = s.getText(doc);
            return t == null ? "" : t.replaceAll("\\s+", " ").trim();
        } catch (Exception e) {
            return "";
        }
    }
}
