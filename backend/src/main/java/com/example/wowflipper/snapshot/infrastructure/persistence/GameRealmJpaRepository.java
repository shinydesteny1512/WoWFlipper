package com.example.wowflipper.snapshot.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GameRealmJpaRepository extends JpaRepository<GameRealmEntity, Long> {
    Optional<GameRealmEntity> findByRealmKeyAndGameBuild(String realmKey, String gameBuild);
}
