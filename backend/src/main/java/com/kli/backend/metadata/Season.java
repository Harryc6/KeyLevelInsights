package com.kli.backend.metadata;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "seasons")
public class Season {
    @Id
    private Integer id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "season_dungeons",
            joinColumns = @JoinColumn(name = "season_id"),
            inverseJoinColumns = @JoinColumn(name = "dungeon_id"))
    private Set<Dungeon> dungeons = new HashSet<>();

    protected Season() {}

    public Season(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public Integer getId() { return id; }

    public String getName() { return name; }

    public Set<Dungeon> getDungeons() { return dungeons; }
}
