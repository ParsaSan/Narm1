package ir.pgu.erp.parser;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static ir.pgu.erp.parser.TextNormalizer.normalize;

/** Missing place is empty. Unrecognized fragments remain in the original row text. */
public record ScheduleSession(String day, LocalTime start, LocalTime end, String place) {
    private static final String CLOCK = "([01]?\\d|2[0-3]):([0-5]\\d)";
    private static final Pattern SESSION = Pattern.compile(
            "^((?:یک|دو|سه|چهار|پنج)?\\s*شنبه|جمعه)\\s+" + CLOCK
            + "\\s*(?:[-–—]|تا)\\s*" + CLOCK + "(?!\\d)\\s*(.*)$");

    public static List<ScheduleSession> parse(String text) {
        var result = new ArrayList<ScheduleSession>();
        for (String part : normalize(text).split("\\*\\*")) {
            var match = SESSION.matcher(part.trim());
            if (!match.matches()) continue;
            var start = LocalTime.of(Integer.parseInt(match.group(2)), Integer.parseInt(match.group(3)));
            var end = LocalTime.of(Integer.parseInt(match.group(4)), Integer.parseInt(match.group(5)));
            if (start.isBefore(end)) {
                result.add(new ScheduleSession(match.group(1).replace(" ", "").replace("سهشنبه", "سه‌شنبه"), start, end, match.group(6).trim()));
            }
        }
        return List.copyOf(result);
    }
}