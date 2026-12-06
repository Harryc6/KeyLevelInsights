package com.kli.backend.blizzard.profiles;

import com.kli.backend.blizzard.profiles.dto.CharacterSpecializations;
import com.kli.backend.blizzard.profiles.dto.TalentLoadout;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

@JsonTest
class CharacterSpecializationsJsonTest {
    @Autowired private JsonMapper mapper;

    @Test
    void activeHeroTreeBelongsToTheActiveSpecNotEveryActiveLoadout() throws IOException {
        var profile = readProfile();
        assertThat(profile.character().id()).isEqualTo(175115260L);
        assertThat(profile.character().slug()).isEqualTo("ekirn");
        assertThat(profile.character().realm().slug()).isEqualTo("emerald-dream");
        assertThat(profile.activeSpecialization().id()).isEqualTo(270);
        assertThat(profile.activeHeroTalentTree().id()).isEqualTo(64);

        var mistweaver = profile.specializations().stream()
                .filter(s -> s.specialization().id() == profile.activeSpecialization().id()).findFirst().orElseThrow();
        assertThat(mistweaver.loadouts()).filteredOn(TalentLoadout::active).singleElement()
                .satisfies(loadout -> assertThat(loadout.selectedHeroTalentTree()).isEqualTo(profile.activeHeroTalentTree()));
        var brewmaster = profile.specializations().stream().filter(s -> s.specialization().id() == 268).findFirst().orElseThrow();
        assertThat(brewmaster.loadouts()).filteredOn(TalentLoadout::active).singleElement()
                .satisfies(loadout -> assertThat(loadout.selectedHeroTalentTree().id()).isEqualTo(66));
    }

    @Test
    void distinguishesNodeTalentAndSpellIdsAndRetainsTooltipFreeSelections() throws IOException {
        var spec = readProfile().specializations().getFirst();
        var slot = spec.pvpTalentSlots().getFirst();
        assertThat(slot.slotNumber()).isEqualTo(2);
        assertThat(slot.selected().talent().id()).isEqualTo(5603);
        var loadout = spec.loadouts().getFirst();
        assertThat(loadout.talentLoadoutCode()).startsWith("C4QA");
        assertThat(loadout.selectedClassTalentTree().name()).isEqualTo("Monk");
        assertThat(loadout.selectedSpecTalentTree().name()).isEqualTo("Mistweaver");
        assertThat(loadout.selectedSpecTalents().getFirst().id()).isEqualTo(101134);
        assertThat(loadout.selectedHeroTalents().getFirst().id()).isEqualTo(101222);
        var node = loadout.selectedClassTalents().getFirst();
        assertThat(node.id()).isEqualTo(80691);
        assertThat(node.defaultPoints()).isEqualTo(1);
        assertThat(node.tooltip().talent().id()).isEqualTo(106511);
        assertThat(node.tooltip().spellTooltip().spell().id()).isEqualTo(115175);
        assertThat(node.tooltip().spellTooltip().powerCost()).isEqualTo("3,000 Mana per sec");
        var bare = loadout.selectedClassTalents().get(1);
        assertThat(bare.rank()).isEqualTo(1);
        assertThat(bare.tooltip()).isNull();
        assertThat(bare.defaultPoints()).isNull();
    }

    private CharacterSpecializations readProfile() throws IOException {
        try (var input = new ClassPathResource("blizzard/character-specializations.json").getInputStream()) {
            return mapper.readValue(input, CharacterSpecializations.class);
        }
    }
}
