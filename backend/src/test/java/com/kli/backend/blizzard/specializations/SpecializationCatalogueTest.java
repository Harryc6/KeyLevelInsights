package com.kli.backend.blizzard.specializations;

import com.kli.backend.blizzard.dto.BlizzardHref;
import com.kli.backend.blizzard.dto.BlizzardNamedReference;
import com.kli.backend.blizzard.dto.BlizzardTypeReference;
import com.kli.backend.blizzard.enums.SpecRole;
import com.kli.backend.blizzard.specializations.dto.SpecializationDetails;
import com.kli.backend.blizzard.specializations.dto.SpecializationIndex;
import org.junit.jupiter.api.Test;
import org.mockito.MockMakers;

import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class SpecializationCatalogueTest {
    private final SpecializationClient client = mock(SpecializationClient.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    private final SpecializationCatalogue catalogue = new SpecializationCatalogue(client);

    @Test
    void discoversNewCharacterSpecsForMetadataAndRoleLookupsWithoutRefetching() throws Exception {
        var holy = reference(65, "Holy");
        var newHealer = reference(9001, "Fixture Healer");
        var tank = reference(66, "Protection");
        var pet = reference(74, "Ferocity");
        when(client.fetchSpecializationIndex()).thenReturn(new SpecializationIndex(null,
                List.of(holy, newHealer, tank), List.of(pet)));
        var holyDetails = stubDetails(holy, SpecRole.HEALER);
        var newDetails = stubDetails(newHealer, SpecRole.HEALER);
        var tankDetails = stubDetails(tank, SpecRole.TANK);

        catalogue.fetchSpecializations().run(null);

        verify(client).fetchSpecializationIndex();
        for (var ref : List.of(holy, newHealer, tank)) verify(client).fetchSpecialization(ref.key().href());
        assertThat(catalogue.getSpecs()).containsExactlyInAnyOrder(holyDetails, newDetails, tankDetails);
        assertThat(catalogue.getSpecIdsByRole(SpecRole.HEALER)).containsExactlyInAnyOrder(65, 9001);
        assertThat(catalogue.getSpecIdsByRole(SpecRole.TANK)).containsExactly(66);
        verifyNoMoreInteractions(client);
    }

    @Test
    void distinguishesAnUnloadedCatalogueFromALoadedCatalogueWithoutHealers() throws Exception {
        assertThrows(IllegalStateException.class, catalogue::getSpecs);
        assertThrows(IllegalStateException.class, () -> catalogue.getSpecIdsByRole(SpecRole.HEALER));

        var tank = reference(66, "Protection");
        when(client.fetchSpecializationIndex()).thenReturn(new SpecializationIndex(null, List.of(tank), List.of()));
        stubDetails(tank, SpecRole.TANK);
        catalogue.fetchSpecializations().run(null);

        assertThat(catalogue.getSpecIdsByRole(SpecRole.HEALER)).isEmpty();
    }

    private static BlizzardNamedReference reference(int id, String name) {
        return new BlizzardNamedReference(new BlizzardHref(URI.create("https://example.test/spec/" + id)), name, id);
    }

    private SpecializationDetails stubDetails(BlizzardNamedReference ref, SpecRole role) {
        var details = new SpecializationDetails(null, ref.id(), null, ref.name(), null, null,
                new BlizzardTypeReference<>(role, role.name()));
        when(client.fetchSpecialization(ref.key().href())).thenReturn(details);
        return details;
    }
}
