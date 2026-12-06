package com.kli.backend.characters;

import java.math.BigDecimal;

public record RankedSpecEntry(
        long characterId,
        String name,
        String realm,
        String region,
        BigDecimal rating,
        long scoreRank,
        long eligiblePopulation
) {}

