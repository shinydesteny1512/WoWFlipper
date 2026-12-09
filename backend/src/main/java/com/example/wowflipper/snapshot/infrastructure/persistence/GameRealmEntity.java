package com.example.wowflipper.snapshot.infrastructure.persistence;

import jakarta.persistence.*;
import lombok.Getter;

@Getter
@Entity
@Table(name = "game_realm")
public class GameRealmEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "realm_key", nullable = false, length = 160)
    private String realmKey;

    @Column(name = "game_build", nullable = false, length = 40)
    private String gameBuild;

    protected GameRealmEntity() {
    }

    public GameRealmEntity(String realmKey, String gameBuild) {
        this.realmKey = realmKey;
        this.gameBuild = gameBuild;
    }

}
