package com.example.ai.security;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Component
public class PiiRedactor {

    private static final Pattern EMAIL =
            Pattern.compile(
                    "(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b"
            );

    private static final Pattern MOBILE =
            Pattern.compile(
                    "(?<!\\d)(?:\\+91[- ]?)?[6-9]\\d{9}(?!\\d)"
            );

    private static final Pattern LONG_NUMBER =
            Pattern.compile(
                    "(?<!\\d)\\d{12,19}(?!\\d)"
            );

    public String redact(String input) {

        if (input == null || input.isBlank()) {
            return input;
        }

        String result = EMAIL.matcher(input)
                .replaceAll("[REDACTED_EMAIL]");

        result = MOBILE.matcher(result)
                .replaceAll("[REDACTED_MOBILE]");

        result = LONG_NUMBER.matcher(result)
                .replaceAll("[REDACTED_NUMBER]");

        return result;
    }
}