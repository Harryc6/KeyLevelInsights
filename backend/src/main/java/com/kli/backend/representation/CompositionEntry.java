package com.kli.backend.representation;

import java.util.List;

public record CompositionEntry(List<Integer> specIds, long runs, double averageRating) {}
