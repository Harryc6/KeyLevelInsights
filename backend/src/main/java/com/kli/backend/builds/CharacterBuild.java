package com.kli.backend.builds;

import com.kli.backend.characters.CharacterSpec;
import com.kli.backend.metadata.Season;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "character_builds", uniqueConstraints = @UniqueConstraint(columnNames = {"season_id", "character_spec_id"}))
public class CharacterBuild {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "season_id", nullable = false, updatable = false)
    private Season season;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "character_spec_id", nullable = false, updatable = false)
    private CharacterSpec characterSpec;

    @Column(name = "loadout_code", nullable = false, columnDefinition = "text")
    private String loadoutCode;

    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    @ElementCollection
    @CollectionTable(name = "character_build_items", joinColumns = @JoinColumn(name = "build_id", nullable = false))
    @MapKeyColumn(name = "slot", nullable = false)
    @Column(name = "item_id", nullable = false)
    private Map<String, Integer> itemsBySlot = new HashMap<>();

    protected CharacterBuild() {}

    public CharacterBuild(Season season, CharacterSpec characterSpec, String loadoutCode, Instant observedAt, Map<String, Integer> itemsBySlot) {
        this.season = season;
        this.characterSpec = characterSpec;
        replaceObservation(loadoutCode, observedAt, itemsBySlot);
    }

    public void replaceObservation(String loadoutCode, Instant observedAt, Map<String, Integer> equippedItems) {
        this.loadoutCode = loadoutCode;
        this.observedAt = observedAt;
        itemsBySlot.keySet().retainAll(equippedItems.keySet());
        itemsBySlot.putAll(equippedItems);
    }

    public Long getId() {
        return id;
    }

    public Season getSeason() {
        return season;
    }

    public void setSeason(Season season) {
        this.season = season;
    }

    public CharacterSpec getCharacterSpec() {
        return characterSpec;
    }

    public void setCharacterSpec(CharacterSpec characterSpec) {
        this.characterSpec = characterSpec;
    }

    public String getLoadoutCode() {
        return loadoutCode;
    }

    public void setLoadoutCode(String loadoutCode) {
        this.loadoutCode = loadoutCode;
    }

    public Instant getObservedAt() {
        return observedAt;
    }

    public void setObservedAt(Instant observedAt) {
        this.observedAt = observedAt;
    }

    public Map<String, Integer> getItemsBySlot() {
        return Collections.unmodifiableMap(itemsBySlot);
    }

    public void setItemsBySlot(Map<String, Integer> itemsBySlot) {
        this.itemsBySlot = itemsBySlot;
    }

}
