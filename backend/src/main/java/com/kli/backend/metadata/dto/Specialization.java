package com.kli.backend.metadata.dto;

import com.kli.backend.blizzard.enums.SpecRole;

public record Specialization(int specId, String specName, int classId, String className, SpecRole specRole) {
}
