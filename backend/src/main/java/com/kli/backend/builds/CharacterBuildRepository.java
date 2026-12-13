package com.kli.backend.builds;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CharacterBuildRepository extends JpaRepository<CharacterBuild, Long> {

    Optional<CharacterBuild> findBySeason_IdAndCharacterSpec_Id(int seasonId, long characterSpecId);

}
