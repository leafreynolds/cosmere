package leaf.cosmere.feruchemy.gametest;

import leaf.cosmere.api.Metals;
import leaf.cosmere.feruchemy.common.Feruchemy;
import leaf.cosmere.feruchemy.common.registries.FeruchemyItems;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

@GameTestHolder(Feruchemy.MODID)
@PrefixGameTestTemplate(false)
public class MetalmindEquipGameTests
{
	private static final Metals.MetalType IRON = Metals.MetalType.IRON;

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void medallionHasOneSlotOfItsOwn(GameTestHelper helper)
	{
		FakePlayer player = survivalPlayer(helper);
		ICurioStacksHandler medallions = slot(helper, player, "medallion");
		helper.assertTrue(medallions.getSlots() == 1, "expected 1 medallion slot, found " + medallions.getSlots());

		ItemStack medallion = new ItemStack(FeruchemyItems.METAL_MEDALLIONS.get(IRON).get());
		helper.assertTrue(medallions.getStacks().isItemValid(0, medallion), "a medallion doesn't fit the medallion slot");
		helper.assertFalse(medallions.getStacks().isItemValid(0, new ItemStack(FeruchemyItems.METAL_RINGS.get(IRON).get())), "a ring fits the medallion slot");
		helper.assertFalse(slot(helper, player, "necklace").getStacks().isItemValid(0, medallion), "a medallion fits a necklace slot");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void rightClickEquipsEachMetalmind(GameTestHelper helper)
	{
		assertRightClickEquips(helper, new ItemStack(FeruchemyItems.METAL_RINGS.get(IRON).get()), "ring");
		assertRightClickEquips(helper, new ItemStack(FeruchemyItems.METAL_BRACELETS.get(IRON).get()), "bracelet");
		assertRightClickEquips(helper, new ItemStack(FeruchemyItems.METAL_NECKLACES.get(IRON).get()), "necklace");
		assertRightClickEquips(helper, new ItemStack(FeruchemyItems.METAL_MEDALLIONS.get(IRON).get()), "medallion");
		//nicrosil metalminds are a different class, so check them too
		assertRightClickEquips(helper, new ItemStack(FeruchemyItems.METAL_MEDALLIONS.get(Metals.MetalType.NICROSIL).get()), "medallion");
		assertRightClickEquips(helper, new ItemStack(FeruchemyItems.BANDS_OF_MOURNING.get()), "medallion");
		helper.succeed();
	}

	//like armour, a full slot swaps with what's in hand
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void rightClickSwapsAFullMedallionSlot(GameTestHelper helper)
	{
		FakePlayer player = survivalPlayer(helper);
		ItemStack iron = new ItemStack(FeruchemyItems.METAL_MEDALLIONS.get(IRON).get());
		ItemStack tin = new ItemStack(FeruchemyItems.METAL_MEDALLIONS.get(Metals.MetalType.TIN).get());
		slot(helper, player, "medallion").getStacks().setStackInSlot(0, iron);

		player.setItemInHand(InteractionHand.MAIN_HAND, tin);
		CommonHooks.onItemRightClick(player, InteractionHand.MAIN_HAND);

		helper.assertTrue(slot(helper, player, "medallion").getStacks().getStackInSlot(0).is(tin.getItem()), "the tin medallion wasn't equipped");
		helper.assertTrue(player.getMainHandItem().is(iron.getItem()), "the iron medallion didn't come back to the hand");
		helper.succeed();
	}

	private static void assertRightClickEquips(GameTestHelper helper, ItemStack stack, String slotId)
	{
		FakePlayer player = survivalPlayer(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
		CommonHooks.onItemRightClick(player, InteractionHand.MAIN_HAND);

		ItemStack worn = slot(helper, player, slotId).getStacks().getStackInSlot(0);
		helper.assertTrue(worn.is(stack.getItem()), stack.getItem() + " wasn't equipped into " + slotId + ", slot holds " + worn);
		helper.assertTrue(player.getMainHandItem().isEmpty(), stack.getItem() + " stayed in hand after equipping");
	}

	private static FakePlayer survivalPlayer(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, new BlockPos(3, 2, 3));
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	private static ICurioStacksHandler slot(GameTestHelper helper, FakePlayer player, String id)
	{
		return CuriosApi.getCuriosInventory(player)
				.flatMap(curios -> curios.getStacksHandler(id))
				.orElseThrow(() -> new IllegalStateException("player has no " + id + " curio slot"));
	}
}
