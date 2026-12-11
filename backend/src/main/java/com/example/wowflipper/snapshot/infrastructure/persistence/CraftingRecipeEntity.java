package com.example.wowflipper.snapshot.infrastructure.persistence;

import com.example.wowflipper.shared.CraftingReagent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

@Getter
@Entity
@Table(name = "crafting_recipe")
public class CraftingRecipeEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "realm_key", nullable = false, length = 160)
    private String realmKey;
    @Column(name = "game_build", nullable = false, length = 40)
    private String gameBuild;
    @Column(name = "profession_id", nullable = false)
    private int professionId;
    @Column(name = "profession_name", nullable = false, length = 160)
    private String professionName;
    @Column(name = "recipe_key", nullable = false, length = 80)
    private String recipeKey;
    @Column(name = "source", nullable = false, length = 20)
    private String source;
    @Column(name = "recipe_name", nullable = false, length = 300)
    private String recipeName;
    @Column(name = "output_item_id", nullable = false)
    private int outputItemId;
    @Column(name = "output_quantity", nullable = false)
    private int outputQuantity;
    @Column(nullable = false)
    private boolean supported;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "reagents", nullable = false, columnDefinition = "jsonb")
    private List<CraftingReagent> reagents;

    protected CraftingRecipeEntity() {
    }

    public CraftingRecipeEntity(String realmKey, String gameBuild, int professionId, String professionName,
                               String recipeKey, String recipeName, int outputItemId, int outputQuantity,
                               boolean supported, List<CraftingReagent> reagents) {
        this(realmKey, gameBuild, professionId, professionName, recipeKey, recipeName, outputItemId,
                outputQuantity, supported, reagents, "ADDON");
    }

    public CraftingRecipeEntity(String realmKey, String gameBuild, int professionId, String professionName,
                                String recipeKey, String recipeName, int outputItemId, int outputQuantity,
                                boolean supported, List<CraftingReagent> reagents, String source) {
        this.realmKey = realmKey;
        this.gameBuild = gameBuild;
        this.professionId = professionId;
        this.professionName = professionName;
        this.recipeKey = recipeKey;
        this.source = source;
        this.recipeName = recipeName;
        this.outputItemId = outputItemId;
        this.outputQuantity = outputQuantity;
        this.supported = supported;
        this.reagents = List.copyOf(reagents);
    }
}
