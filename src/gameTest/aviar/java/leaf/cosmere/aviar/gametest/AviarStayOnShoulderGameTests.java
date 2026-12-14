package leaf.cosmere.aviar.gametest;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.entity.AviarBirdTags;
import leaf.cosmere.aviar.common.entity.AviarShoulders;
import leaf.cosmere.aviar.mixin.PlayerAccessor;
import leaf.cosmere.gametest.HarnessGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

//aviar ride out hits, falls and water but still hop off for flight and sleep
@GameTestHolder(Aviar.MODID)
@PrefixGameTestTemplate(false)
public class AviarStayOnShoulderGameTests
{
	private static final BlockPos POS = new BlockPos(3, 2, 3);
	private static final BlockPos AIR = new BlockPos(3, 5, 3);

	private static CompoundTag shoulderTag(Entity entity)
	{
		final CompoundTag tag = AviarBirdTags.save(entity);
		entity.discard();
		return tag;
	}

	private static CompoundTag aviarTag(GameTestHelper helper, Player owner)
	{
		return shoulderTag(AviarTestUtil.spawnTamedAviar(helper, owner, POS.east(2)));
	}

	private static CompoundTag parrotTag(GameTestHelper helper)
	{
		return shoulderTag(helper.spawnWithNoFreeWill(EntityType.PARROT, POS.east(2)));
	}

	private static ServerPlayer owner(GameTestHelper helper, BlockPos pos)
	{
		final ServerPlayer owner = AviarTestUtil.makeOwner(helper);
		//new players are handed a starting item by other modules
		owner.getInventory().clearContent();
		owner.moveTo(helper.absoluteVec(pos.getCenter()));
		return owner;
	}

	private static List<AviarBird> birdsNear(GameTestHelper helper, Player player)
	{
		return helper.getLevel().getEntitiesOfClass(
				AviarBird.class, player.getBoundingBox().inflate(3));
	}

	//the fake player hurts nothing, so a plain mock player takes the hit
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void hurtKeepsAviarDropsParrot(GameTestHelper helper)
	{
		final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.moveTo(helper.absoluteVec(POS.getCenter()));
		((PlayerAccessor) player).cosmere$setShoulderEntityLeft(aviarTag(helper, player));
		((PlayerAccessor) player).cosmere$setShoulderEntityRight(parrotTag(helper));

		final boolean hurt = player.hurt(player.damageSources().generic(), 1);

		helper.assertTrue(hurt, "mock player took no damage");
		helper.assertTrue(AviarBirdTags.isAviar(player.getShoulderEntityLeft()),
				"aviar was knocked off by the hit");
		helper.assertTrue(player.getShoulderEntityRight().isEmpty(),
				"parrot stayed on through the hit");
		final List<Parrot> parrots = helper.getLevel().getEntitiesOfClass(
				Parrot.class, player.getBoundingBox().inflate(3),
				p -> !(p instanceof AviarBird));
		helper.assertTrue(parrots.size() == 1, "expected one parrot, found " + parrots.size());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void fallingKeepsAviar(GameTestHelper helper)
	{
		final ServerPlayer owner = owner(helper, AIR);
		((PlayerAccessor) owner).cosmere$setShoulderEntityLeft(aviarTag(helper, owner));
		owner.fallDistance = 2;

		owner.doTick();

		final boolean kept = AviarBirdTags.isAviar(owner.getShoulderEntityLeft());
		final boolean falling = owner.fallDistance > 0.5F;
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(falling, "fall distance was reset before the shoulder check");
		helper.assertTrue(kept, "aviar fell off while falling");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void waterKeepsAviar(GameTestHelper helper)
	{
		helper.setBlock(POS, Blocks.WATER);
		final ServerPlayer owner = owner(helper, POS);
		((PlayerAccessor) owner).cosmere$setShoulderEntityLeft(aviarTag(helper, owner));

		owner.doTick();

		final boolean wet = owner.isInWater();
		final boolean kept = AviarBirdTags.isAviar(owner.getShoulderEntityLeft());
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(wet, "player is not in the water");
		helper.assertTrue(kept, "aviar fell off in the water");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void creativeFlightDropsAviar(GameTestHelper helper)
	{
		final ServerPlayer owner = owner(helper, POS);
		((PlayerAccessor) owner).cosmere$setShoulderEntityLeft(aviarTag(helper, owner));
		owner.getAbilities().flying = true;

		owner.doTick();

		final boolean empty = owner.getShoulderEntityLeft().isEmpty();
		final List<AviarBird> birds = birdsNear(helper, owner);
		final boolean alive = birds.size() == 1 && birds.get(0).isAlive();
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(empty, "aviar stayed on during creative flight");
		helper.assertTrue(alive, "expected one live aviar, found " + birds.size());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void shouldDropAviarWhenGliding(GameTestHelper helper)
	{
		final ServerPlayer owner = owner(helper, AIR);
		owner.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
		owner.setOnGround(false);

		final boolean started = owner.tryToStartFallFlying();
		final boolean gliding = owner.isFallFlying();
		final boolean drops = AviarShoulders.shouldDropAviar(owner);
		AviarTestUtil.removeOwner(helper, owner);
		helper.assertTrue(started && gliding, "player did not start gliding");
		helper.assertTrue(drops, "gliding should drop the aviar");
		helper.succeed();
	}
}
