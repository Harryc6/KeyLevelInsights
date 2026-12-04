package com.kli.backend.representation;

import java.util.List;

public record CompositionReport(int period, int keyLevel, Integer dungeon, long totalRuns,
                                long distinctCompositions, List<CompositionEntry> compositions) {}
