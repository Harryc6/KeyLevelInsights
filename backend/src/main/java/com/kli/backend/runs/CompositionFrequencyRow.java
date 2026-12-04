package com.kli.backend.runs;

public record CompositionFrequencyRow(
        Integer[] composition,
        long runs,
        double averageRating,
        long totalRuns,
        long distinctCompositions
) {}

