package leaf.cosmere.aviar.blocks;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.blocks.AviarPerchBlock;
import leaf.cosmere.aviar.common.registries.AviarBlocks;
import leaf.cosmere.common.registration.impl.BlockRegistryObject;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.Map;

public class AviarBlockModelsGen extends BlockStateProvider
{
	public AviarBlockModelsGen(PackOutput output, ExistingFileHelper existingFileHelper)
	{
		super(output, Aviar.MODID, existingFileHelper);
	}

	@Override
	protected void registerStatesAndModels()
	{
		final ModelFile template = perchTemplate();
		for (Map.Entry<WoodType, BlockRegistryObject<AviarPerchBlock, BlockItem>> entry
				: AviarBlocks.PERCHES.entrySet())
		{
			final AviarPerchBlock block = entry.getValue().getBlock();
			final String planks = "block/" + entry.getKey().name() + "_planks";
			final ModelFile model = models()
					.getBuilder(entry.getValue().getRegistryName().getPath())
					.parent(template)
					.texture("planks", mcLoc(planks))
					.texture("particle", mcLoc(planks));

			//the template faces north, the crossbar running east to west
			horizontalBlock(block, model);
			simpleBlockItem(block, model);
		}
	}

	//square base, one post, crossbar near the top
	private BlockModelBuilder perchTemplate()
	{
		final BlockModelBuilder template = models().getBuilder("block/aviar_perch")
				.parent(new ModelFile.UncheckedModelFile("block/block"))
				.texture("particle", "#planks");
		addBox(template, 3, 0, 3, 13, 2, 13);
		addBox(template, 7, 2, 7, 9, 12, 9);
		addBox(template, 1, 12, 7, 15, 14, 9);
		return template;
	}

	private static void addBox(BlockModelBuilder model,
	                           float x1, float y1, float z1, float x2, float y2, float z2)
	{
		model.element()
				.from(x1, y1, z1)
				.to(x2, y2, z2)
				.allFaces((dir, face) -> face
						.texture("#planks")
						.cullface(cullFace(dir, y1)))
				.end();
	}

	//only the base touches a block edge, so only its bottom can be culled
	private static Direction cullFace(Direction dir, float y1)
	{
		return dir == Direction.DOWN && y1 == 0 ? Direction.DOWN : null;
	}
}
