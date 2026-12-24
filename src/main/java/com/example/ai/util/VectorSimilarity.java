package com.example.ai.util;

public final class VectorSimilarity {

    private VectorSimilarity() {
    }

    public static double cosineSimilarity(
            float[] vectorA,
            float[] vectorB) {

        if (vectorA == null || vectorB == null) {
            throw new IllegalArgumentException(
                    "Vectors cannot be null");
        }

        if (vectorA.length != vectorB.length
                || vectorA.length == 0) {

            throw new IllegalArgumentException(
                    "Vectors must have equal, non-zero dimensions");
        }

        double dotProduct = 0.0;
        double magnitudeA = 0.0;
        double magnitudeB = 0.0;

        for (int i = 0; i < vectorA.length; i++) {

            dotProduct += vectorA[i] * vectorB[i];

            magnitudeA += vectorA[i] * vectorA[i];

            magnitudeB += vectorB[i] * vectorB[i];
        }

        if (magnitudeA == 0 || magnitudeB == 0) {
            throw new IllegalArgumentException(
                    "Zero magnitude vectors are invalid");
        }

        return dotProduct /
                (Math.sqrt(magnitudeA) * Math.sqrt(magnitudeB));
    }
}