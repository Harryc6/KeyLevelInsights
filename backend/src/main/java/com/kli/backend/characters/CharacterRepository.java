package com.kli.backend.characters;

import com.kli.backend.blizzard.enums.Region;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface CharacterRepository extends JpaRepository<Character, Long> {

    Page<Character> findAllByRegion(Region region, Pageable pageable);

    List<Character> findAllByRegionAndRealmAndNameIn(Region region, String realm, Collection<String> names);

}
