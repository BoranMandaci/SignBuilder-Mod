package com.boran.signbuilder.item;

import net.minecraft.core.Registry;
import com.boran.signbuilder.block.SignStructure;
import com.boran.signbuilder.block.SignpostBlock;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import dev.architectury.registry.registries.DeferredRegister;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.Arrays;

public final class MaterialSignpostRecipe extends ShapedRecipe {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create("signbuilder", Registry.RECIPE_SERIALIZER_REGISTRY);
    private static final Serializer SERIALIZER = new Serializer();

    static {
        SERIALIZERS.register("material_signpost", () -> SERIALIZER);
    }

    private MaterialSignpostRecipe(ShapedRecipe recipe) {
        super(recipe.getId(), recipe.getGroup(), recipe.getWidth(), recipe.getHeight(),
                recipe.getIngredients(), recipe.getResultItem());
    }

    public static void register() { SERIALIZERS.register(); }

    @Override public RecipeSerializer<?> getSerializer() { return SERIALIZER; }

    private static final class Serializer extends ShapedRecipe.Serializer {
        @Override
        public ShapedRecipe fromJson(ResourceLocation id, JsonObject json) {
            String name = GsonHelper.getAsString(json, "structure");
            var material = Arrays.stream(SignStructure.values())
                    .filter(value -> value.getSerializedName().equals(name)).findFirst()
                    .orElseThrow(() -> new JsonSyntaxException("Unknown signpost material " + name));
            var recipe = super.fromJson(id, json);
            SignpostBlock.withMaterial(recipe.getResultItem(), material);
            return new MaterialSignpostRecipe(recipe);
        }

        @Override
        public ShapedRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new MaterialSignpostRecipe(super.fromNetwork(id, buf));
        }
    }
}
