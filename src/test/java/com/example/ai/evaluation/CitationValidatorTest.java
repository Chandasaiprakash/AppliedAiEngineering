package com.example.ai.evaluation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CitationValidatorTest {

    private CitationValidator citationValidator;

    @BeforeEach
    void setUp() {
        citationValidator = new CitationValidator();
    }

    @Test
    void shouldAcceptValidCitation() {

        String answer =
                "Failed transfers are reviewed by operations [S1].";

        Set<String> validCitationIds =
                Set.of("S1", "S2");

        boolean result =
                citationValidator.hasOnlyValidCitations(
                        answer,
                        validCitationIds
                );

        assertThat(result).isTrue();
    }

    @Test
    void shouldRejectUnknownCitation() {

        String answer =
                "All failed transfers are refunded within 24 hours [S3].";

        Set<String> validCitationIds =
                Set.of("S1", "S2");

        boolean result =
                citationValidator.hasOnlyValidCitations(
                        answer,
                        validCitationIds
                );

        assertThat(result).isFalse();
    }

    @Test
    void shouldAcceptMultipleValidCitations() {

        String answer =
                "The operations team reviews the transfer [S1] " +
                        "and follows the escalation procedure [S2].";

        Set<String> validCitationIds =
                Set.of("S1", "S2");

        boolean result =
                citationValidator.hasOnlyValidCitations(
                        answer,
                        validCitationIds
                );

        assertThat(result).isTrue();
    }

    @Test
    void shouldRejectAnswerContainingOneInvalidCitation() {

        String answer =
                "The transfer is reviewed [S1] and refunded [S99].";

        Set<String> validCitationIds =
                Set.of("S1", "S2");

        boolean result =
                citationValidator.hasOnlyValidCitations(
                        answer,
                        validCitationIds
                );

        assertThat(result).isFalse();
    }

    @Test
    void shouldAcceptAnswerWithoutCitations() {

        String answer =
                "I couldn't find sufficient information to answer that.";

        Set<String> validCitationIds = Set.of();

        boolean result =
                citationValidator.hasOnlyValidCitations(
                        answer,
                        validCitationIds
                );

        assertThat(result).isTrue();
    }

    @Test
    void shouldRejectNullAnswer() {

        boolean result =
                citationValidator.hasOnlyValidCitations(
                        null,
                        Set.of("S1")
                );

        assertThat(result).isFalse();
    }
}