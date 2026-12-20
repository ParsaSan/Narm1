package ir.pgu.erp.parser;

import java.util.regex.Pattern;

public final class TextNormalizer {

    private static final Pattern ARTICLE_18 =
            Pattern.compile("\\(\\s*ماده\\s*18[^)]*\\)");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private TextNormalizer() {}

    public static String normalize(String s) {
        if (s == null) return "";
        String t = s
                .replace('\u064A', '\u06CC')   // ي -> ی
                .replace('\u0643', '\u06A9')   // ك -> ک
                .replace("\u0640", "")         // کشیده
                .replace('\u200C', ' ')        // ZWNJ مثل فاصله
                .replace('\u00A0', ' ');
        t = toAsciiDigits(t);
        t = ARTICLE_18.matcher(t).replaceAll(" ");
        return SPACES.matcher(t).replaceAll(" ").trim();
    }

    private static String toAsciiDigits(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            if (c >= '\u06F0' && c <= '\u06F9') sb.append((char) ('0' + (c - '\u06F0')));
            else if (c >= '\u0660' && c <= '\u0669') sb.append((char) ('0' + (c - '\u0660')));
            else sb.append(c);
        }
        return sb.toString();
    }
}