package leaf.cosmere.sandmastery.client.render;

import leaf.cosmere.sandmastery.common.Sandmastery;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

//the mother-of-pearl sheen follows the texture: any model face drawn with one of these gets it
public final class PearlModels
{
	private static final Set<ResourceLocation> PEARL_TEXTURES = Set.of(
			Sandmastery.rl("block/glowing_sand"),
			//mastered sand
			Sandmastery.rl("block/golden_sand"));

	//models are swapped out on resource reload, so the old wrappers can go with them
	private static final Map<BakedModel, BakedModel> PEARL_ONLY = new WeakHashMap<>();

	private PearlModels()
	{
	}

	public static boolean isPearl(BakedQuad quad)
	{
		return PEARL_TEXTURES.contains(quad.getSprite().contents().name());
	}

	// just the pearl faces of a model, drawn with the sheen. Renderers that draw block models themselves layer this over them
	public static BakedModel pearlOnly(BakedModel model)
	{
		return PEARL_ONLY.computeIfAbsent(model, PearlOnlyModel::new);
	}

	// items get the sheen as an extra render pass, in inventories, hands, item frames and on the ground
	public static void wrapItemModels(ModelEvent.ModifyBakingResult event)
	{
		event.getModels().replaceAll((location, model) -> "inventory".equals(location.variant()) && hasPearl(model) ? new PearlItemModel(model) : model);
	}

	private static boolean hasPearl(BakedModel model)
	{
		final RandomSource random = RandomSource.create(42);
		for (Direction side : Direction.values())
		{
			if (model.getQuads(null, side, random, ModelData.EMPTY, null).stream().anyMatch(PearlModels::isPearl))
			{
				return true;
			}
		}
		return model.getQuads(null, null, random, ModelData.EMPTY, null).stream().anyMatch(PearlModels::isPearl);
	}

	private static final class PearlOnlyModel extends BakedModelWrapper<BakedModel>
	{
		private PearlOnlyModel(BakedModel original)
		{
			super(original);
		}

		//vanilla callers still use the old form
		@Override
		@SuppressWarnings("deprecation")
		public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource rand)
		{
			return super.getQuads(state, side, rand).stream().filter(PearlModels::isPearl).toList();
		}

		@Override
		public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource rand, @NotNull ModelData extraData, @Nullable RenderType renderType)
		{
			return super.getQuads(state, side, rand, extraData, renderType).stream().filter(PearlModels::isPearl).toList();
		}

		@Override
		public @NotNull List<RenderType> getRenderTypes(@NotNull ItemStack itemStack, boolean fabulous)
		{
			return List.of(PearlRenderType.PEARL);
		}
	}

	private static final class PearlItemModel extends BakedModelWrapper<BakedModel>
	{
		private PearlItemModel(BakedModel original)
		{
			super(original);
		}

		@Override
		public @NotNull List<BakedModel> getRenderPasses(@NotNull ItemStack itemStack, boolean fabulous)
		{
			final List<BakedModel> passes = new ArrayList<>(originalModel.getRenderPasses(itemStack, fabulous));
			passes.add(pearlOnly(originalModel));
			return passes;
		}
	}
}
