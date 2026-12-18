package leaf.cosmere.gametest;

import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.common.commands.subcommands.RealmCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

//the realm hop lands like spreadplayers, on safe ground near the same column
@GameTestHolder(Cosmere.MODID)
@PrefixGameTestTemplate(false)
public class RealmGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, skyAccess = true)
	public static void realmHopStepsOutOfWater(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		clearOverhead(level, helper.absolutePos(BlockPos.ZERO), 7);
		//a stone rim round a pool, the middle three out from the rim
		for (int x = 0; x <= 6; x++)
		{
			for (int z = 0; z <= 6; z++)
			{
				final boolean rim = x == 0 || z == 0 || x == 6 || z == 6;
				helper.setBlock(new BlockPos(x, 1, z), rim ? Blocks.STONE : Blocks.WATER);
			}
		}
		final BlockPos middle = helper.absolutePos(new BlockPos(3, 1, 3));
		final int x = middle.getX();
		final int z = middle.getZ();
		final BlockPos spot = RealmCommand.safeSpot(level, x, z, 4, false, RealmCommand.OPEN_SKY);
		helper.assertTrue(spot != null, "the rim should be found");
		helper.assertTrue(spot.getY() == middle.getY() + 1, "should stand on the rim, y " + spot.getY());
		helper.assertTrue(level.getBlockState(spot.below()).is(Blocks.STONE), "should stand on stone");
		final int dx = spot.getX() - x;
		final int dz = spot.getZ() - z;
		helper.assertTrue(dx * dx + dz * dz == 9, "should take the nearest rim block, went " + dx + " " + dz);

		//out of reach of the rim, wet lets you land on the pool itself
		helper.assertTrue(RealmCommand.safeSpot(level, x, z, 1, false, RealmCommand.OPEN_SKY) == null,
				"no dry ground in reach should give nothing");
		final BlockPos wet = RealmCommand.safeSpot(level, x, z, 0, true, RealmCommand.OPEN_SKY);
		helper.assertTrue(wet != null && wet.getX() == x && wet.getZ() == z && wet.getY() == middle.getY() + 1,
				"wet allowed should stay on the column's surface, got " + wet);

		//lava never counts, wet or not, the pool turned to stone so water can't harden it
		for (int px = 1; px <= 5; px++)
		{
			for (int pz = 1; pz <= 5; pz++)
			{
				helper.setBlock(new BlockPos(px, 1, pz), Blocks.STONE);
			}
		}
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.LAVA);
		helper.assertTrue(RealmCommand.safeSpot(level, x, z, 0, true, RealmCommand.OPEN_SKY) == null,
				"lava should never be a landing");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void realmHopFindsRoomUnderARoof(GameTestHelper helper)
	{
		final ServerLevel level = helper.getLevel();
		//a floor at 1 and a roof at 5, like a nether cave
		for (int x = 0; x <= 4; x++)
		{
			for (int z = 0; z <= 4; z++)
			{
				helper.setBlock(new BlockPos(x, 1, z), Blocks.NETHERRACK);
				helper.setBlock(new BlockPos(x, 5, z), Blocks.NETHERRACK);
			}
		}
		final BlockPos middle = helper.absolutePos(new BlockPos(2, 1, 2));
		final int roof = middle.getY() + 4;
		final BlockPos spot = RealmCommand.safeSpot(level, middle.getX(), middle.getZ(), 0, false, roof + 1);
		helper.assertTrue(spot != null && spot.getY() == middle.getY() + 1,
				"should land on the cave floor under the roof, got " + spot);

		//without the roof scan it would stand on top of the roof instead
		final BlockPos open = RealmCommand.safeSpot(level, middle.getX(), middle.getZ(), 0, false,
				RealmCommand.OPEN_SKY);
		helper.assertTrue(open == null || open.getY() > roof, "open sky lands above the roof, got " + open);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void realmNamesEveryDimension(GameTestHelper helper)
	{
		final RootCommandNode<CommandSourceStack> root =
				helper.getLevel().getServer().getCommands().getDispatcher().getRoot();
		final CommandNode<CommandSourceStack> cosmere = root.getChild(Cosmere.MODID);
		final CommandNode<CommandSourceStack> debug = cosmere == null ? null : cosmere.getChild("debug");
		final CommandNode<CommandSourceStack> module = debug == null ? null : debug.getChild("shared");
		helper.assertTrue(module != null && module.getChild("realm") != null,
				"/cosmere debug shared realm should exist");
		helper.assertTrue(cosmere.getChild("realm") == null && root.getChild("realm") == null,
				"realm should only be a debug command");
		helper.assertTrue(cosmere.getChild("effects") == null && module.getChild("effects") != null,
				"effects should only be a debug command");
		final CommandNode<CommandSourceStack> structure = module.getChild("structure");
		helper.assertTrue(cosmere.getChild("structure") == null && structure != null,
				"structure should only be a debug command");
		for (String verb : new String[]{"save", "setup", "export", "list"})
		{
			helper.assertTrue(structure.getChild(verb) != null, "structure " + verb + " should exist");
		}

		final Map<String, ResourceKey<Level>> names = RealmCommand.names(helper.getLevel().getServer());
		helper.assertValueEqual(names.get("overworld"), Level.OVERWORLD, "overworld");
		helper.assertValueEqual(names.get("nether"), Level.NETHER, "nether drops its the_");
		helper.assertValueEqual(names.get("end"), Level.END, "end drops its the_");
		helper.assertTrue(names.size() >= helper.getLevel().getServer().levelKeys().size(),
				"every dimension should have a name, got " + names.keySet());
		helper.succeed();
	}

	private static void clearOverhead(ServerLevel level, BlockPos corner, int size)
	{
		final int floor = corner.getY() + 8;
		final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = corner.getX() - 2; x < corner.getX() + size + 2; x++)
		{
			for (int z = corner.getZ() - 2; z < corner.getZ() + size + 2; z++)
			{
				for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y > floor; y--)
				{
					level.setBlock(pos.set(x, y - 1, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		}
	}
}
