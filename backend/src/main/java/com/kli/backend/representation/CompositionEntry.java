package com.kli.backend.representation;

import java.math.BigDecimal;
import java.util.List;

public record CompositionEntry(List<Integer> specIds, long runs, BigDecimal averageRating) {}
