package com.kli.backend.characters;

public record CharacterSpecScoreRow(long characterId, long characterSpecId, double previousRating, double calculatedRating) {}
