package com.example.wowflipper.snapshot.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface MarketSnapshotJpaRepository extends JpaRepository<MarketSnapshotEntity, String> {
    @Query(value = """
            select s.snapshot_id as "snapshotId", r.realm_key as "realm", r.game_build as "gameBuild",
                   s.completed_at as "completedAt", s.item_count as "itemCount",
                   s.imported_at as "importedAt", s.scan_type as "scanType"
            from market_snapshot s join game_realm r on r.id = s.realm_id
            order by s.completed_at desc limit 1
            """, nativeQuery = true)
    Optional<LatestSnapshotProjection> findLatestSnapshot();
}
