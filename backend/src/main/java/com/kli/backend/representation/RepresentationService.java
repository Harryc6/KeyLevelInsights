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

    public PeriodSpecFrequency getSpecFrequencyByPeriod(int period) {
        List<SpecFrequencyRow> rows = repository.findSpecFrequenciesByPeriod(period);
        return buildPeriodSpecFrequency(period, rows);
    }

    public PeriodSpecFrequency getSpecFrequencyByPeriodAndDungeon(int period, int dungeon) {
        List<SpecFrequencyRow> rows = repository.findSpecFrequenciesByPeriodAndDungeon(period, dungeon);
        return buildPeriodSpecFrequency(period, rows);
    }

    public PeriodSpecFrequency getSpecFrequencyByPeriodAndRole(int period, SpecRole role) {
        List<Integer> specIds = catalogue.getSpecIdsByRole(role);
        List<SpecFrequencyRow> rows = repository.findSpecFrequenciesByPeriodAndSpecIn(period, specIds);
        return buildPeriodSpecFrequency(period, rows);
    }

    public PeriodSpecFrequency getSpecFrequencyByPeriodDungeonAndRole(int period, int dungeon, SpecRole role) {
        List<Integer> specIds = catalogue.getSpecIdsByRole(role);
        List<SpecFrequencyRow> rows = repository.findSpecFrequenciesByPeriodAndDungeonAndSpecIn(period, dungeon, specIds);
        return buildPeriodSpecFrequency(period, rows);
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
