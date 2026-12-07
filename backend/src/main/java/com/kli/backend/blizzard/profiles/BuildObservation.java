package com.kli.backend.blizzard.profiles;

import java.time.Instant;
import java.util.List;

public record BuildObservation(long characterId, int specId, String loadoutCode, List<ObservedItem> items, Instant observedAt) {
    public BuildObservation {
        items = List.copyOf(items);
    }
}
