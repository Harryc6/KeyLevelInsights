package com.kli.backend.metadata;

import com.kli.backend.blizzard.specializations.SpecializationCatalogue;
import com.kli.backend.metadata.dto.Specialization;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MetadataService {

    private final SpecializationCatalogue specializationCatalogue;

    public MetadataService(SpecializationCatalogue specializationCatalogue) {
        this.specializationCatalogue = specializationCatalogue;
    }

    public List<Specialization> getSpecializations() {
        return specializationCatalogue.getSpecs().stream().map(spec ->
                new Specialization(spec.id(), spec.name(), spec.playableClass().id(), spec.playableClass().name(), spec.role().type())).toList();
    }

}
