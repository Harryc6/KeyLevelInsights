package com.kli.backend.runs;

import java.math.BigDecimal;

public record CompositionFrequencyRow(
        Integer[] composition,
        long runs,
        BigDecimal averageRating,
        long totalRuns,
        long distinctCompositions
) {}

