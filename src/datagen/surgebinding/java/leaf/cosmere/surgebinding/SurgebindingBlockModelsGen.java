/*
 * File updated ~ 8 - 10 - 2024 ~ Leaf
 */

package leaf.cosmere.surgebinding;

import leaf.cosmere.api.helpers.RegistryHelper;
import leaf.cosmere.api.providers.IBlockProvider;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.CremLayerBlock;
import leaf.cosmere.surgebinding.common.blocks.GemBlock;
import leaf.cosmere.surgebinding.common.blocks.GemCuttingStationBlock;
import leaf.cosmere.surgebinding.common.blocks.GemCuttingStationBlock.Part;
import leaf.cosmere.surgebinding.common.blocks.GemOreBlock;
import leaf.cosmere.surgebinding.common.blocks.HighstormBasketBlock;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import leaf.cosmere.surgebinding.common.blocks.OathgateKeyholeBlock;
import leaf.cosmere.surgebinding.common.blocks.OathgateLampBlock;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.List;
import java.util.stream.Stream;
import java.util.function.Supplier;

public class SurgebindingBlockModelsGen extends BlockStateProvider
{
	public SurgebindingBlockModelsGen(PackOutput generator, ExistingFileHelper existingFileHelper)
	{
		super(generator, Surgebinding.MODID, existingFileHelper);
	}

	@Override
	protected void registerStatesAndModels()
	{
		List<Block> irregularBlocks = Stream.concat(
				SurgebindingBlocks.PLANT_BLOCKS.stream().map(IBlockProvider::getBlock),
				Stream.of(SurgebindingBlocks.SMALL_SAPPHIRE_BUD.getBlock(),
						SurgebindingBlocks.MEDIUM_SAPPHIRE_BUD.getBlock(),
						SurgebindingBlocks.LARGE_SAPPHIRE_BUD.getBlock(),
						SurgebindingBlocks.SAPPHIRE_CLUSTER.getBlock())
		).toList();
		for (IBlockProvider itemRegistryObject : SurgebindingBlocks.BLOCKS.getAllBlocks())
		{
			final Block block = itemRegistryObject.getBlock();
			if (block instanceof GemBlock)
			{
				ModelFile blockModel = models().withExistingParent("gem_block", Cosmere.rl("block/shapes/cube_all_tinted"))
						.texture("all", Surgebinding.rl("block/gem_block"));

				simpleBlock(block, blockModel);
				continue;
			}
			else if (block instanceof GemOreBlock)
			{
				//Special thanks to @Random & @sciwhiz12  on discord who helped me get these running
				//To get the overlay working, you need to tell the blocks they have transparency, which I've donne in the ClientSetup script.
				final boolean deepslate = RegistryHelper.get(block).getPath().contains("deepslate");

				final String stoneType = deepslate ? "block/gem_ore_block_deepslate" : "block/gem_ore_block";
				final String stoneFileName = deepslate ? "gem_ore_block_deepslate" : "gem_ore_block";

				ModelFile blockModel = models().withExistingParent(stoneFileName, Cosmere.rl("block/shapes/cube_with_tint_overlay"))
						.texture("all", Surgebinding.rl(stoneType))
						.texture("overlay", Surgebinding.rl("block/gem_ore_block_tint_overlay"));

				simpleBlock(block, blockModel);
				continue;
			}
			else if (block instanceof GemCuttingStationBlock)
			{
				//vanilla's stonecutter for the saw, vanilla sets its cutout in code so the model has to ask for it
				ModelFile saw = models().withExistingParent("gem_cutting_station_saw", mcLoc("block/stonecutter"))
						.renderType("cutout");
				//the bench matches the stonecutter's 9 pixel base so the halves line up
				ModelFile bench = models().withExistingParent("gem_cutting_station_bench", mcLoc("block/block"))
						.texture("particle", mcLoc("block/stonecutter_bottom"))
						.texture("bottom", mcLoc("block/stonecutter_bottom"))
						.texture("top", mcLoc("block/smithing_table_top"))
						.texture("side", mcLoc("block/stonecutter_side"))
						.element()
						.from(0, 0, 0)
						.to(16, 9, 16)
						.face(Direction.DOWN).uvs(0, 0, 16, 16).texture("#bottom").cullface(Direction.DOWN).end()
						.face(Direction.UP).uvs(0, 0, 16, 16).texture("#top").end()
						.face(Direction.NORTH).uvs(0, 7, 16, 16).texture("#side").cullface(Direction.NORTH).end()
						.face(Direction.SOUTH).uvs(0, 7, 16, 16).texture("#side").cullface(Direction.SOUTH).end()
						.face(Direction.WEST).uvs(0, 7, 16, 16).texture("#side").cullface(Direction.WEST).end()
						.face(Direction.EAST).uvs(0, 7, 16, 16).texture("#side").cullface(Direction.EAST).end()
						.end();
				getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
						.modelFile(state.getValue(GemCuttingStationBlock.PART) == Part.SAW ? saw : bench)
						.rotationY(((int) state.getValue(GemCuttingStationBlock.FACING).toYRot() + 180) % 360)
						.build());
				gemCuttingStationItem();
				continue;
			}
			else if (block instanceof OathgateKeyholeBlock)
			{
				//slot faces into the control room
				ModelFile keyhole = models().orientable("oathgate_keyhole", mcLoc("block/polished_blackstone"),
						modLoc("block/oathgate_keyhole_front"), mcLoc("block/polished_blackstone"));
				horizontalBlock(block, keyhole);
				simpleBlockItem(block, keyhole);
				continue;
			}
			else if (block instanceof OathgateLampBlock)
			{
				ModelFile lamp = oathgateLamp();
				horizontalBlock(block, lamp);
				simpleBlockItem(block, lamp);
				continue;
			}
			else if (block instanceof HighstormBasketBlock)
			{
				ModelFile basket = highstormBasket();
				horizontalBlock(block, basket);
				simpleBlockItem(block, basket);
				continue;
			}
			else if (block instanceof CremLayerBlock)
			{
				cremLayers(block);
				continue;
			}
			else if (irregularBlocks.contains(block))
			{
				continue;
			}

			simpleBlock(itemRegistryObject.getBlock());
		}

	}

	private void cremLayers(Block block)
	{
		final ModelFile[] heights = new ModelFile[CremLayerBlock.MAX_LAYERS + 1];
		final String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
		for (int layers = 1; layers <= CremLayerBlock.MAX_LAYERS; layers++)
		{
			final int h = layers * 2;
			heights[layers] = models().withExistingParent(name + "_height" + h, mcLoc("block/block"))
					.texture("particle", Surgebinding.rl("block/" + name))
					.texture("texture", Surgebinding.rl("block/" + name))
					.element()
					.from(0, 0, 0)
					.to(16, h, 16)
					.face(Direction.DOWN).uvs(0, 0, 16, 16).texture("#texture").cullface(Direction.DOWN).end()
					.face(Direction.UP).uvs(0, 0, 16, 16).texture("#texture").cullface(
							h == 16 ? Direction.UP : null).end()
					.face(Direction.NORTH).uvs(0, 16 - h, 16, 16).texture("#texture").cullface(Direction.NORTH).end()
					.face(Direction.SOUTH).uvs(0, 16 - h, 16, 16).texture("#texture").cullface(Direction.SOUTH).end()
					.face(Direction.WEST).uvs(0, 16 - h, 16, 16).texture("#texture").cullface(Direction.WEST).end()
					.face(Direction.EAST).uvs(0, 16 - h, 16, 16).texture("#texture").cullface(Direction.EAST).end()
					.end();
		}
		getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
				.modelFile(heights[state.getValue(CremLayerBlock.LAYERS)])
				.build());

		//crem clay
		itemModels().withExistingParent(name, mcLoc("item/generated"))
				.texture("layer0", Surgebinding.rl("item/" + name));
	}

	private ModelFile oathgateLamp()
	{
		BlockModelBuilder model = models().withExistingParent("oathgate_lamp", mcLoc("block/block"))
				.renderType("cutout")
				.texture("particle", mcLoc("block/iron_block"))
				.texture("metal", mcLoc("block/iron_block"))
				.texture("lattice", mcLoc("block/iron_bars"))
				.texture("gem", Surgebinding.rl("block/gem_block"));
		model.element()
				.from(6, 5, 8)
				.to(10, 11, 12)
				.allFaces((dir, face) -> face.texture("#gem").tintindex(0))
				.end();

		var lattice = model.element().from(5, 4, 7).to(11, 12, 13);
		for (Direction side : Direction.Plane.HORIZONTAL)
		{
			lattice.face(side).texture("#lattice").end();
		}
		lattice.end();
		int[][] metal = {
				{5, 3, 7, 11, 4, 13},
				{5, 12, 7, 11, 13, 13},
				{7, 7, 13, 9, 9, 15},
				{6, 4, 15, 10, 12, 16}
		};
		for (int[] m : metal)
		{
			model.element()
					.from(m[0], m[1], m[2])
					.to(m[3], m[4], m[5])
					.allFaces((dir, face) -> face.texture("#metal"))
					.end();
		}
		return model;
	}

	private ModelFile highstormBasket()
	{
		BlockModelBuilder model = models().withExistingParent("highstorm_basket", mcLoc("block/block"))
				.renderType("cutout")
				.texture("particle", Surgebinding.rl("block/highstorm_basket"))
				.texture("lattice", Surgebinding.rl("block/highstorm_basket"))
				.texture("floor", mcLoc("block/bamboo_planks"));
		model.element()
				.from(2, 0, 2)
				.to(14, 1, 14)
				.allFaces((dir, face) -> face.texture("#floor"))
				.end();
		int[][] walls = {{2, 2, 14, 3}, {2, 13, 14, 14}, {2, 3, 3, 13}, {13, 3, 14, 13}};
		for (int[] w : walls)
		{
			model.element()
					.from(w[0], 0, w[1])
					.to(w[2], 9, w[3])
					.allFaces((dir, face) -> face.texture("#lattice"))
					.end();
		}
		//keeps the spheres from blowing away
		model.element()
				.from(2, 9, 2)
				.to(14, 10, 14)
				.allFaces((dir, face) -> face.texture("#lattice"))
				.end();
		return model;
	}

	//the item shows both halves side by side, shrunk to fit a slot
	//the item view turns the model round, so the saw goes on the +x side to show on the left like a placed station
	private void gemCuttingStationItem()
	{
		ItemModelBuilder item = itemModels().withExistingParent("gem_cutting_station", mcLoc("block/block"))
				.renderType("cutout")
				.texture("particle", mcLoc("block/stonecutter_bottom"))
				.texture("bottom", mcLoc("block/stonecutter_bottom"))
				.texture("saw_top", mcLoc("block/stonecutter_top"))
				.texture("bench_top", mcLoc("block/smithing_table_top"))
				.texture("side", mcLoc("block/stonecutter_side"))
				.texture("saw", mcLoc("block/stonecutter_saw"));

		//the two bases share a 9 pixel height, the bench's from -8 to 8 and the saw's from 8 to 24
		for (int[] base : new int[][]{{-8, 8}, {8, 24}})
		{
			final String top = base[0] < 0 ? "#bench_top" : "#saw_top";
			item.element()
					.from(base[0], 0, 0)
					.to(base[1], 9, 16)
					.face(Direction.DOWN).uvs(0, 0, 16, 16).texture("#bottom").end()
					.face(Direction.UP).uvs(0, 0, 16, 16).texture(top).end()
					.face(Direction.NORTH).uvs(0, 7, 16, 16).texture("#side").end()
					.face(Direction.SOUTH).uvs(0, 7, 16, 16).texture("#side").end()
					.face(Direction.WEST).uvs(0, 7, 16, 16).texture("#side").end()
					.face(Direction.EAST).uvs(0, 7, 16, 16).texture("#side").end()
					.end();
		}

		//the blade, as vanilla's stonecutter draws it
		item.element()
				.from(9, 9, 8)
				.to(23, 16, 8)
				.face(Direction.NORTH).uvs(1, 9, 15, 16).texture("#saw").end()
				.face(Direction.SOUTH).uvs(15, 9, 1, 16).texture("#saw").end()
				.end();

		item.transforms()
				.transform(ItemDisplayContext.GUI).rotation(30, 225, 0).scale(0.4f).end()
				.transform(ItemDisplayContext.GROUND).translation(0, 3, 0).scale(0.15f).end()
				.transform(ItemDisplayContext.FIXED).scale(0.33f).end()
				.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).rotation(75, 45, 0).translation(0, 2.5f, 0).scale(0.25f).end()
				.transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND).rotation(75, 45, 0).translation(0, 2.5f, 0).scale(0.25f).end()
				.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND).rotation(0, 45, 0).scale(0.25f).end()
				.transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND).rotation(0, 225, 0).scale(0.25f).end()
				.end();
	}

	public void simpleBlock(Supplier<? extends Block> blockSupplier)
	{
		simpleBlock(blockSupplier.get());
	}


	@Override
	public void simpleBlock(Block block, ModelFile model)
	{
		super.simpleBlock(block, model);
		this.simpleBlockItem(block, model);
	}
}