package com.kli.backend.characters;

import java.math.BigDecimal;

public record CharacterSpecScoreRow(long characterId, long characterSpecId, BigDecimal previousRating, BigDecimal calculatedRating) {}
