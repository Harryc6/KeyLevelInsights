package com.kli.backend.blizzard.profiles;

import java.time.Instant;

public record BuildObservation(long characterId, int specId, String loadoutCode, Instant observedAt) {
}
