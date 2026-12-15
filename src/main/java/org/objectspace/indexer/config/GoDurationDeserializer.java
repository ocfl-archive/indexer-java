package org.objectspace.indexer.config;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

import java.io.IOException;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GoDurationDeserializer parses Go-style duration strings (e.g. "100s", "15m", "500ms", "2h", "1h30m")
 * into standard java.time.Duration objects.
 */
public class GoDurationDeserializer extends JsonDeserializer<Duration> {

    private static final Pattern DURATION_PATTERN = Pattern.compile("(\\d+)(ns|us|µs|ms|s|m|h)");

    @Override
    public Duration deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        String text = p.getText();
        return parseGoDuration(text);
    }

    public static Duration parseGoDuration(String text) {
        if (text == null || text.isBlank()) {
            return Duration.ZERO;
        }

        text = text.trim();
        Matcher matcher = DURATION_PATTERN.matcher(text);
        Duration total = Duration.ZERO;
        boolean matchedAny = false;

        while (matcher.find()) {
            matchedAny = true;
            long value = Long.parseLong(matcher.group(1));
            String unit = matcher.group(2);
            switch (unit) {
                case "ns" -> total = total.plusNanos(value);
                case "us", "µs" -> total = total.plusNanos(value * 1_000);
                case "ms" -> total = total.plusMillis(value);
                case "s" -> total = total.plusSeconds(value);
                case "m" -> total = total.plusMinutes(value);
                case "h" -> total = total.plusHours(value);
            }
        }

        if (!matchedAny) {
            try {
                long seconds = Long.parseLong(text);
                return Duration.ofSeconds(seconds);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Cannot parse Go duration: " + text);
            }
        }

        return total;
    }
}
