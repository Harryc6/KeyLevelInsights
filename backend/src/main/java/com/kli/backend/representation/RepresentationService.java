package com.kli.backend.representation;

import com.kli.backend.blizzard.enums.SpecRole;
import com.kli.backend.blizzard.specializations.SpecializationCatalogue;
import com.kli.backend.runs.RunParticipantRepository;
import com.kli.backend.runs.SpecFrequencyRow;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class RepresentationService {

    private final RunParticipantRepository repository;


    private final SpecializationCatalogue catalogue;

    public RepresentationService(RunParticipantRepository repository, SpecializationCatalogue catalogue) {
        this.repository = repository;
        this.catalogue = catalogue;
    }

    public PeriodSpecFrequency getSpecFrequencyByPeriodDungeonAndRole(int period, Integer dungeon, SpecRole role) {
        List<Integer> specIds = role == null ? null : catalogue.getSpecIds(role);
        List<SpecFrequencyRow> rows = specIds == null ?
                repository.findSpecFrequenciesByPeriodAndDungeon(period, dungeon) : repository.findSpecFrequenciesByPeriodAndDungeonAndSpecIn(period, dungeon, specIds);
        return buildPeriodSpecFrequency(period, rows);
    }

    public CompositionReport getCompositions(int period, int keyLevel, Integer dungeon) {
        var rows = repository.findCompositionFrequenciesByPeriodAndKeyLevelAndDungeon(period, keyLevel, dungeon);
        if (rows.isEmpty()) return new CompositionReport(period, keyLevel, dungeon, 0, 0, List.of());

        var first = rows.getFirst();
        var entries = rows.stream()
                .map(row -> new CompositionEntry(List.of(row.composition()), row.runs(), row.averageRating()))
                .toList();
        return new CompositionReport(period, keyLevel, dungeon, first.totalRuns(), first.distinctCompositions(), entries);
    }

    private static @NonNull PeriodSpecFrequency buildPeriodSpecFrequency(int period, List<SpecFrequencyRow> rows) {
        List<KeyLevelSpecFrequency> keyLevelFrequencies = new ArrayList<>();
        List<SpecFrequency> specFrequencies = new ArrayList<>();
        int keyLevel = -1;

        for (SpecFrequencyRow row : rows) {
            if (keyLevel == -1) keyLevel = row.keyLevel();

            if (keyLevel != row.keyLevel()) {
                keyLevelFrequencies.add(new KeyLevelSpecFrequency(keyLevel, specFrequencies));
                keyLevel = row.keyLevel();
                specFrequencies = new ArrayList<>();
            }
            specFrequencies.add(new SpecFrequency(row.specId(), row.count()));
        }
        if (!specFrequencies.isEmpty()) keyLevelFrequencies.add(new KeyLevelSpecFrequency(keyLevel, specFrequencies));

        return new PeriodSpecFrequency(period, keyLevelFrequencies);
    }

}
