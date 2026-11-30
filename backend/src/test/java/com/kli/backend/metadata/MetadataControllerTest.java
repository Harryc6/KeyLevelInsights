package com.kli.backend.metadata;

import com.kli.backend.blizzard.dto.BlizzardNamedReference;
import com.kli.backend.blizzard.dto.BlizzardTypeReference;
import com.kli.backend.blizzard.enums.SpecRole;
import com.kli.backend.blizzard.specializations.SpecializationCatalogue;
import com.kli.backend.blizzard.specializations.dto.SpecializationDetails;
import org.junit.jupiter.api.Test;
import org.mockito.MockMakers;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MetadataControllerTest {
    @Test
    void distinguishesProtectionPaladinAndWarriorBySpecAndClass() throws Exception {
        var catalogue = mock(SpecializationCatalogue.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        when(catalogue.getSpecs()).thenReturn(List.of(protection(73, 1, "Warrior"), protection(66, 2, "Paladin")));
        var mvc = MockMvcBuilders.standaloneSetup(new MetadataController(new MetadataService(catalogue))).build();

        mvc.perform(get("/api/metadata/specializations"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        [
                          {"specId":66,"specName":"Protection","classId":2,"className":"Paladin","specRole":"TANK"},
                          {"specId":73,"specName":"Protection","classId":1,"className":"Warrior","specRole":"TANK"}
                        ]
                        """, JsonCompareMode.LENIENT));
    }

    private static SpecializationDetails protection(int specId, int classId, String className) {
        return new SpecializationDetails(null, specId, new BlizzardNamedReference(null, className, classId),
                "Protection", null, null, new BlizzardTypeReference<>(SpecRole.TANK, "Tank"));
    }
}
