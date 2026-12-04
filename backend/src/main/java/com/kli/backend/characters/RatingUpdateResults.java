package com.kli.backend.characters;

public record RatingUpdateResults(int specsChanged, double ratingDelta) {

    public double averageDelta() {
        if (specsChanged == 0) return 0.0;
        return ratingDelta / specsChanged;
    }
}
