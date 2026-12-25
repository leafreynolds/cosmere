package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

//arriving on a buried floor
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class OathgateLandingGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void travellersClimbOutOfCrust(GameTestHelper helper)
	{
		var level = helper.getLevel();
		//crem crust over the far floor
		helper.setBlock(new BlockPos(5, 1, 3), Blocks.STONE);
		helper.setBlock(new BlockPos(5, 2, 3), Blocks.STONE);
		Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 1, 3));
		Frame from = new Frame(level, helper.absolutePos(new BlockPos(1, 0, 3)), Direction.SOUTH, 3, 3,
				List.of(), true);
		Frame to = new Frame(level, helper.absolutePos(new BlockPos(5, 0, 3)), Direction.SOUTH, 3, 3,
				List.of(), true);
		OathgateTravel.move(List.of(cow), from, to);

		double floor = helper.absolutePos(new BlockPos(5, 3, 3)).getY();
		helper.assertTrue(cow.getY() >= floor, "the cow should stand on the crust, not in it");
		helper.assertTrue(level.noBlockCollision(cow, cow.getBoundingBox()), "the cow should not be stuck");
		helper.succeed();
	}
}
