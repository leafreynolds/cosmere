package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.common.structure.StructureBuildData.Build;
import leaf.cosmere.common.structure.StructureBuilds;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.OathgateKeyholeBlock;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;

//template build spaces
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class StructureBuildGameTests
{
	//box 1..5, 1..3, 2..6 on the test floor
	private static final BlockPos FLOOR = new BlockPos(3, 1, 4);
	private static final Vec3i SIZE = new Vec3i(5, 3, 5);

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void buildSpacesExportAndReload(GameTestHelper helper)
	{
		ServerLevel level = helper.getLevel();
		//unique so parallel runs never share a file
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath("cosmere",
				"test_build/" + UUID.randomUUID());
		StructureTemplateManager manager = level.getStructureManager();
		try
		{
			Build build = StructureBuilds.setup(level, id, helper.absolutePos(FLOOR), SIZE);
			helper.assertTrue(build.origin().equals(helper.absolutePos(new BlockPos(1, 1, 2))),
					"box should centre on the floor block");
			helper.assertBlockPresent(Blocks.STRUCTURE_VOID, new BlockPos(1, 1, 2));
			helper.assertBlockPresent(Blocks.STRUCTURE_VOID, new BlockPos(5, 3, 6));

			BlockPos save = new BlockPos(0, 1, 1);
			helper.assertBlockPresent(Blocks.STRUCTURE_BLOCK, save);
			StructureBlockEntity block = (StructureBlockEntity) level.getBlockEntity(helper.absolutePos(save));
			helper.assertTrue(block != null && block.getMode() == StructureMode.SAVE
					&& block.getStructureName().equals(id.toString())
					&& block.getStructureSize().equals(SIZE)
					&& helper.absolutePos(save).offset(block.getStructurePos()).equals(build.origin()),
					"save block should frame the box");
			helper.assertBlockPresent(Blocks.STRUCTURE_BLOCK, new BlockPos(0, 1, 0));

			//one stone, one cleared spot, the rest untouched
			helper.setBlock(FLOOR, Blocks.STONE);
			helper.setBlock(new BlockPos(3, 2, 4), Blocks.AIR);
			//a broken save block changes nothing
			block.setStructureSize(new Vec3i(1, 1, 1));

			StructureBuilds.Export export = StructureBuilds.export(level, build, "test");
			helper.assertTrue(export.saved() && Files.exists(export.path()), "export should write the nbt");
			StructureTemplate template = manager.get(id).orElseThrow();
			helper.assertTrue(template.getSize().equals(SIZE), "template should be the whole box");

			//setup again starts from the export
			helper.setBlock(FLOOR, Blocks.DIRT);
			StructureBuilds.setup(level, id, helper.absolutePos(FLOOR), SIZE);
			helper.assertBlockPresent(Blocks.STONE, FLOOR);
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 2, 4));
			helper.assertBlockPresent(Blocks.STRUCTURE_VOID, new BlockPos(1, 1, 2));
			helper.succeed();
		}
		finally
		{
			try
			{
				Files.deleteIfExists(manager.createAndValidatePathToGeneratedStructure(id, ".nbt"));
			}
			catch (IOException ignored)
			{
			}
			manager.remove(id);
		}
	}

	private static final BlockPos KEYHOLE = new BlockPos(3, 2, 0);
	//ring averaging to 3 3
	private static final int[][] LAMPS = {
			{0, 2}, {0, 4}, {6, 2}, {6, 4}, {2, 0}, {4, 0}, {2, 6}, {4, 6}, {1, 1}, {5, 5}
	};

	private static List<String> problems(GameTestHelper helper, String kind)
	{
		ResourceLocation id = Surgebinding.rl("oathgate/" + kind + "/kholinar");
		StructureBuilds.Check check = StructureBuilds.preset(id).orElseThrow().check();
		BoundingBox box = BoundingBox.fromCorners(helper.absolutePos(new BlockPos(0, 1, 0)),
				helper.absolutePos(new BlockPos(6, 3, 6)));
		return check.problems(helper.getLevel(), box).stream().map(StructureBuildGameTests::key).toList();
	}

	private static String key(Component c)
	{
		return c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString();
	}

	//own batch, other gate tests scan for lamps
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "structure_build_lamps")
	public static void oathgateBuildsAreChecked(GameTestHelper helper)
	{
		String prefix = "command.surgebinding.structure.";
		helper.assertTrue(problems(helper, "city").equals(List.of(prefix + "no_keyhole")),
				"an empty room should want a keyhole");
		helper.assertTrue(problems(helper, "shadesmar_city").equals(List.of(prefix + "no_keyhole")),
				"an empty platform should want a keyhole");

		helper.setBlock(KEYHOLE, SurgebindingBlocks.OATHGATE_KEYHOLE.getBlock().defaultBlockState()
				.setValue(OathgateKeyholeBlock.FACING, Direction.SOUTH));
		helper.assertTrue(problems(helper, "city").equals(List.of(prefix + "lamps")),
				"a keyhole alone should want lamps");
		helper.assertTrue(problems(helper, "shadesmar_city").isEmpty(), "shadesmar needs no lamps");

		for (int[] lamp : LAMPS)
		{
			helper.setBlock(new BlockPos(lamp[0], 3, lamp[1]), SurgebindingBlocks.OATHGATE_LAMP.getBlock());
		}
		helper.assertTrue(problems(helper, "city").isEmpty(), "ten lamps should pass");
		helper.assertTrue(problems(helper, "urithiru").isEmpty(), "urithiru rooms share the check");
		for (int[] lamp : LAMPS)
		{
			helper.setBlock(new BlockPos(lamp[0], 3, lamp[1]), Blocks.AIR);
		}
		helper.setBlock(KEYHOLE, Blocks.AIR);
		helper.succeed();
	}
}
