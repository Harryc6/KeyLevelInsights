package com.kli.backend.blizzard.profiles;

import com.kli.backend.blizzard.profiles.dto.CharacterEquipment;
import com.kli.backend.blizzard.profiles.dto.EquippedItem;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

@JsonTest
class CharacterEquipmentJsonTest {
    @Autowired private JsonMapper mapper;

    @Test
    void preservesEveryCapturedEquipmentFieldAndOptionalVariantWithoutLosingWeaponPrecision() throws IOException {
        var strictMapper = strictMapper();
        var source = readEquipment(strictMapper);
        var equipment = strictMapper.treeToValue(source, CharacterEquipment.class);
        var roundTrip = strictMapper.readTree(strictMapper.writeValueAsString(equipment));

        assertSameJson(source, roundTrip, "$");
        assertThat(equipment.equippedItems()).hasSize(15);
        assertThat(equipment.equippedItems()).filteredOn(item -> item.slot().type().equals("TRINKET_1"))
                .singleElement().satisfies(item -> assertThat(item.item().id()).isEqualTo(270164));
        assertThat(equipment.equippedItems()).filteredOn(item -> item.slot().type().equals("TRINKET_2"))
                .singleElement().satisfies(item -> assertThat(item.item().id()).isEqualTo(281215));

        var weapon = equipment.equippedItems().stream()
                .filter(item -> item.slot().type().equals("MAIN_HAND")).findFirst().orElseThrow().weapon();
        assertThat(weapon.dps().value()).isEqualByComparingTo("72.916664");
    }

    @Test
    void distinguishesAnOmittedItemContextFromZero() throws IOException {
        try (var input = new ClassPathResource("blizzard/equipment-missing-context.json").getInputStream()) {
            var items = mapper.readValue(input, CharacterEquipment.class).equippedItems();
            assertThat(items).extracting(EquippedItem::context).containsExactly(null, 0);
        }
    }

    private JsonMapper strictMapper() {
        return mapper.rebuild()
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .build();
    }

    private ObjectNode readEquipment(JsonMapper jsonMapper) throws IOException {
        try (var input = new ClassPathResource("blizzard/character-equipment.json").getInputStream()) {
            return (ObjectNode) jsonMapper.readTree(input);
        }
    }

    private void assertSameJson(JsonNode expected, JsonNode actual, String path) {
        assertThat(actual).as(path).isNotNull();
        if (expected.isObject()) {
            assertThat(actual.isObject()).as(path).isTrue();
            for (var property : expected.properties()) {
                assertSameJson(property.getValue(), actual.get(property.getKey()), path + "." + property.getKey());
            }
            // Nullable DTO fields may be serialized even when absent from the capture.
            // Defaults such as false, zero or empty lists must not replace an absent value.
            for (var property : actual.properties()) {
                if (!expected.has(property.getKey())) {
                    assertThat(property.getValue().isNull()).as(path + "." + property.getKey()).isTrue();
                }
            }
        } else if (expected.isArray()) {
            assertThat(actual.isArray()).as(path).isTrue();
            assertThat(actual.size()).as(path + " size").isEqualTo(expected.size());
            for (int index = 0; index < expected.size(); index++) {
                assertSameJson(expected.get(index), actual.get(index), path + "[" + index + "]");
            }
        } else if (expected.isNumber()) {
            assertThat(actual.isNumber()).as(path).isTrue();
            assertThat(actual.decimalValue()).as(path).isEqualByComparingTo(expected.decimalValue());
        } else {
            assertThat(actual).as(path).isEqualTo(expected);
        }
    }
}
