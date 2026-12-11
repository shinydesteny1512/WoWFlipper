ALTER TABLE crafting_recipe
    ADD COLUMN source VARCHAR(20) NOT NULL DEFAULT 'ADDON';

ALTER TABLE crafting_recipe
    DROP CONSTRAINT uq_crafting_recipe,
    ADD CONSTRAINT ck_crafting_recipe_source CHECK (source IN ('ADDON', 'BLIZZARD_API')),
    ADD CONSTRAINT uq_crafting_recipe_source
        UNIQUE (realm_key, game_build, profession_id, recipe_key, source);

CREATE INDEX ix_crafting_recipe_source
    ON crafting_recipe (realm_key, game_build, profession_id, source);
