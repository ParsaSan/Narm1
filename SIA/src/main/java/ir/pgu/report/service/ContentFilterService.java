package ir.pgu.report.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class ContentFilterService {

    private static final List<String> BANNED_WORDS = List.of(
            "احمق",
            "بیشعور",
            "بی شعور",
            "عوضی",
            "آشغال",
            "کثافت",
            "لعنتی",
            "حرامزاده",
            "فحش",
            "بی ادب",
            "اسکل",
            "idiot",
            "stupid",
            "shit",
            "fuck",
            "bitch",
            "asshole",
            "bastard"
    );

    private static final List<Pattern> BANNED_PATTERNS = BANNED_WORDS.stream()
            .map(ContentFilterService::normalize)
            .distinct()
            .map(word -> Pattern.compile("(?iu)(?<![\\p{L}\\p{N}])" + Pattern.quote(word) + "(?![\\p{L}\\p{N}])"))
            .toList();

    public void validateClean(String... texts) {
        if (texts == null) return;

        for (String text : texts) {
            if (text == null || text.isBlank()) continue;

            String normalized = normalize(text);
            String collapsedZwnj = normalized.replace(" ", "");

            for (Pattern pattern : BANNED_PATTERNS) {
                if (pattern.matcher(normalized).find()) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "متن ارسالی شامل کلمات نامناسب است و ثبت نشد."
                    );
                }
            }

            // بررسی حالت چسبیده‌نویس‌شده بدون نیم‌فاصله مثل «بیشعور»
            if (collapsedZwnj.contains("بیشعور")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "متن ارسالی شامل کلمات نامناسب است و ثبت نشد."
                );
            }
        }
    }

    private static String normalize(String input) {
        return input
                .replace('ي', 'ی')
                .replace('ك', 'ک')
                .replace('\u200c', ' ')
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase(Locale.ROOT);
    }
}