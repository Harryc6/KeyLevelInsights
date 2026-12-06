package com.kli.backend.metadata;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;

@Entity
@Table(name = "dungeons")
public class Dungeon {
    @Id
    private Integer id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    protected Dungeon() {}

    public Dungeon(int dungeonId, String name) {
        this.id = dungeonId;
        this.name = name;
    }

    public Integer getId() { return id; }

    public String getName() { return name; }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Dungeon dungeon && getId() != null && getId().equals(dungeon.getId()));
    }

    @Override
    public int hashCode() { return getId().hashCode(); }
}
