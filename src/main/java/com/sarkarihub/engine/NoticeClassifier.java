package com.sarkarihub.engine;

import com.sarkarihub.config.AppProperties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Decides if a notice looks like a recruitment, using the keyword lists from application.yml. */
@Component
public class NoticeClassifier {
    public record Result(boolean recruitment, boolean updateLike, int confidence, String advNo) {}

    private static final Pattern ADV = Pattern.compile(
        "(?i)(?:advt?\\.?|advertisement|notification|notice|rectt\\.?)\\s*(?:no\\.?|number)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9/\\-.]{3,24})");
    private final AppProperties props;

    public NoticeClassifier(AppProperties props) { this.props = props; }

    public Result classify(String title, String extra) {
        AppProperties.Engine e = props.getEngine();
        String text = ((title == null ? "" : title) + " " + (extra == null ? "" : extra)).toLowerCase();
        int score = 0;
        for (String k : e.getRecruitmentKeywords()) if (text.contains(k.toLowerCase())) score += 25;
        for (String k : e.getNoiseKeywords()) if (text.contains(k.toLowerCase())) score -= 40;
        score = Math.max(0, Math.min(100, score));
        boolean upd = false;
        for (String k : e.getUpdateKeywords()) if (text.contains(k.toLowerCase())) { upd = true; break; }
        return new Result(score >= e.getNoiseThreshold(), upd, score, findAdv((title == null ? "" : title) + " " + (extra == null ? "" : extra)));
    }

    static String findAdv(String t) {
        Matcher m = ADV.matcher(t);
        while (m.find()) {
            String c = m.group(1).replaceAll("[.\\-/]+$", "");
            if (c.length() >= 5 && c.matches(".*\\d.*")) return c.toUpperCase();
        }
        return null;
    }
}
