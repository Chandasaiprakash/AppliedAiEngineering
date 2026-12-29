package com.example.ai.evaluation;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class CitationValidator {

    private static final Pattern CITATION =
            Pattern.compile("\\[(S\\d+)]");

    public boolean hasOnlyValidCitations(
            String answer,
            Set<String> validCitationIds
    ) {
        if (answer == null) {
            return false;
        }

        Matcher matcher = CITATION.matcher(answer);

        Set<String> usedCitations = matcher.results()
                .map(match -> match.group(1))
                .collect(Collectors.toSet());

        if (validCitationIds == null) {
            return usedCitations.isEmpty();
        }

        return validCitationIds.containsAll(usedCitations);
    }
}
