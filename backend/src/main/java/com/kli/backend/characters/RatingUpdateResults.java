package com.kli.backend.characters;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record RatingUpdateResults(int specsChanged, BigDecimal ratingDelta) {

    public BigDecimal averageDelta() {
        if (specsChanged == 0) return BigDecimal.ZERO;
        BigDecimal count = BigDecimal.valueOf(specsChanged);
        return ratingDelta.divide(count, ratingDelta.scale(), RoundingMode.DOWN);
    }

}
