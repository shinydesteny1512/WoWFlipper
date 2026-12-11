package com.example.wowflipper.snapshot.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface CraftingRecipeJpaRepository extends JpaRepository<CraftingRecipeEntity, Long> {
    @Modifying
    @Query("delete from CraftingRecipeEntity r where r.realmKey = :realm and r.gameBuild = :build and r.source = :source")
    void deleteByRealmAndBuildAndSource(@Param("realm") String realm, @Param("build") String build,
                                        @Param("source") String source);

    @Modifying
    @Query("delete from CraftingRecipeEntity r where r.realmKey = :realm and r.gameBuild = :build and r.source = :source and r.professionId in :professions")
    void deleteByRealmAndBuildAndSourceAndProfessions(@Param("realm") String realm, @Param("build") String build,
                                                       @Param("source") String source,
                                                       @Param("professions") Collection<Integer> professions);

    @Query("select r from CraftingRecipeEntity r where r.realmKey = :realm and r.gameBuild = :build and r.professionId in :professions")
    List<CraftingRecipeEntity> findForProfessions(@Param("realm") String realm, @Param("build") String build,
                                                 @Param("professions") Collection<Integer> professions);

    @Query(value = """
            select distinct on (r.profession_id) r.profession_id as "professionId", r.profession_name as "professionName"
            from crafting_recipe r join game_realm g on g.realm_key = r.realm_key and g.game_build = r.game_build
            join market_snapshot s on s.realm_id = g.id
            where s.snapshot_id = (select snapshot_id from market_snapshot order by completed_at desc limit 1)
            order by r.profession_id, case when r.source = 'BLIZZARD_API' then 0 else 1 end, r.profession_name
            """, nativeQuery = true)
    List<CraftingProfessionRow> findLatestProfessions();

    @Query(value = """
            select g.realm_key as "realmKey", g.game_build as "gameBuild", s.completed_at as "completedAt"
            from market_snapshot s join game_realm g on g.id = s.realm_id
            where s.snapshot_id = (select snapshot_id from market_snapshot order by completed_at desc limit 1)
            """, nativeQuery = true)
    CraftingContext findLatestContext();
}
