/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.feruchemy.gametest;

import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.*;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.investiture.FeruchemyCharge;
import leaf.cosmere.common.investiture.InvestiturePayments;
import leaf.cosmere.common.investiture.MetalStorage;
import leaf.cosmere.feruchemy.common.Feruchemy;
import leaf.cosmere.feruchemy.common.items.MetalmindItem;
import leaf.cosmere.feruchemy.common.registries.FeruchemyItems;
import leaf.cosmere.gametest.CurioTestHelper;
import leaf.cosmere.gametest.HarnessGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosCapability;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@GameTestHolder(Feruchemy.MODID)
@PrefixGameTestTemplate(false)
public class MetalmindGameTests
{
	private static final Metals.MetalType IRON = Metals.MetalType.IRON;

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void metalmindsHoldTheirSizeClass(GameTestHelper helper)
	{
		assertHolds(helper, ring(IRON), 12);
		assertHolds(helper, new ItemStack(FeruchemyItems.METAL_NECKLACES.get(IRON).get()), 36);
		assertHolds(helper, new ItemStack(FeruchemyItems.METAL_BRACELETS.get(IRON).get()), 80);
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sizeClassesStepAtThresholds(GameTestHelper helper)
	{
		int[][] nuggetsToBeu = {{0, 0}, {1, 4}, {7, 4}, {8, 12}, {26, 12}, {27, 36}, {53, 36}, {54, 80}, {80, 80}, {81, 150}, {500, 150}};
		for (int[] pair : nuggetsToBeu)
		{
			long capacity = MetalStorage.capacityForNuggets(pair[0]);
			helper.assertTrue(capacity == InvestitureUnits.fromBeu(pair[1]), pair[0] + " nuggets should hold " + pair[1] + " BEU, holds " + InvestitureUnits.toBeu(capacity));
		}
		helper.succeed();
	}

	//vanilla armour is only a metalmind through the data map, so its store and curio come from the core factory list
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void dataMapMetalmindsGetStoreAndCurio(GameTestHelper helper)
	{
		ItemStack helmet = new ItemStack(Items.IRON_HELMET);
		helper.assertTrue(CosmereItemCapabilities.getInvestitureStore(helmet) != null, "iron helmet has no investiture store");
		helper.assertTrue(helmet.getCapability(CuriosCapability.ITEM) != null, "iron helmet has no curio");
		helper.assertTrue(CosmereItemCapabilities.getInvestitureStore(new ItemStack(Items.DIRT)) == null, "dirt got an investiture store");
		helper.succeed();
	}

	private static void assertHolds(GameTestHelper helper, ItemStack stack, double beu)
	{
		long capacity = ((MetalmindItem) stack.getItem()).getInvestitureCapacity(stack);
		helper.assertTrue(capacity == InvestitureUnits.fromBeu(beu), stack.getItem() + " should hold " + beu + " BEU, holds " + InvestitureUnits.toBeu(capacity));
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void tapIsPaidAcrossMetalminds(GameTestHelper helper)
	{
		UUID me = UUID.randomUUID();
		IInvestitureStore first = filled(ring(IRON), Optional.of(me), InvestitureUnits.fromBeu(3));
		IInvestitureStore second = filled(ring(IRON), Optional.of(me), InvestitureUnits.fromBeu(5));
		ISpender spender = spender(helper, new AccessList().addIdentity(me).addPlanet(Planet.SCADRIAL), first, second);

		//one tap bigger than either metalmind, which used to strand charge
		helper.assertTrue(InvestiturePayments.pay(spender, InvestitureUnits.fromBeu(7), key -> FeruchemyCharge.isChargeFor(key, IRON)), "couldn't tap 7 BEU from 3 + 5");
		helper.assertTrue(InvestitureUnits.toBeu(first.totalAmount() + second.totalAmount()) == 1, "expected 1 BEU of charge left");

		//more than is left takes nothing
		helper.assertFalse(InvestiturePayments.pay(spender, InvestitureUnits.fromBeu(2), key -> FeruchemyCharge.isChargeFor(key, IRON)), "tapped 2 BEU from 1");
		helper.assertTrue(InvestitureUnits.toBeu(first.totalAmount() + second.totalAmount()) == 1, "a failed tap took charge");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void keyedChargeOnlyWorksForItsOwner(GameTestHelper helper)
	{
		UUID me = UUID.randomUUID();
		AccessList myAccess = new AccessList().addIdentity(me).addPlanet(Planet.SCADRIAL);

		IInvestitureStore someoneElses = filled(ring(IRON), Optional.of(UUID.randomUUID()), InvestitureUnits.fromBeu(1));
		helper.assertFalse(InvestiturePayments.pay(spender(helper, myAccess, someoneElses), InvestitureUnits.fromBeu(0.1), key -> FeruchemyCharge.isChargeFor(key, IRON)), "tapped another feruchemist's metalmind");

		IInvestitureStore unkeyed = filled(ring(IRON), Optional.empty(), InvestitureUnits.fromBeu(1));
		helper.assertTrue(InvestiturePayments.pay(spender(helper, myAccess, unkeyed), InvestitureUnits.fromBeu(0.1), key -> FeruchemyCharge.isChargeFor(key, IRON)), "couldn't tap an unkeyed metalmind");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void metalmindOnlyTakesItsOwnMetal(GameTestHelper helper)
	{
		ItemStack ring = ring(IRON);
		IInvestitureStore store = ((MetalmindItem) ring.getItem()).getStore(ring);
		InvestitureKey tinCharge = FeruchemyCharge.key(Metals.MetalType.TIN, Optional.empty());
		helper.assertTrue(store.insert(tinCharge, InvestitureUnits.fromBeu(0.1), false) == 0, "an iron ring took tin charge");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void feruchemistStoresAndTapsTheirRing(GameTestHelper helper)
	{
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		SpiritwebCapability.get(player).ifPresent(spiritweb ->
				spiritweb.giveManifestation(Manifestations.ManifestationTypes.FERUCHEMY.getManifestation(IRON.getID()), 9));
		ItemStack ring = ring(IRON);
		player.setItemInHand(InteractionHand.MAIN_HAND, ring);

		helper.assertTrue(FeruchemyCharge.adjust(player, IRON, InvestitureUnits.fromBeu(5), true), "couldn't store 5 BEU of charge");
		IInvestitureStore store = ((MetalmindItem) ring.getItem()).getStore(ring);
		helper.assertTrue(store.contents().get(0).key().identity().equals(Optional.of(player.getUUID())), "stored charge wasn't keyed to the feruchemist");

		helper.assertTrue(FeruchemyCharge.adjust(player, IRON, -InvestitureUnits.fromBeu(5), true), "couldn't tap back the 5 BEU stored");
		helper.assertTrue(store.totalAmount() == 0, "ring should be empty after tapping it all");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void feruchemistStoresAndTapsTheirWornRing(GameTestHelper helper)
	{
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		SpiritwebCapability.get(player).ifPresent(spiritweb ->
				spiritweb.giveManifestation(Manifestations.ManifestationTypes.FERUCHEMY.getManifestation(IRON.getID()), 9));

		ItemStack worn = CurioTestHelper.equip(helper, player, "ring", ring(IRON));
		IInvestitureStore store = ((MetalmindItem) worn.getItem()).getStore(worn);

		helper.assertTrue(FeruchemyCharge.adjust(player, IRON, InvestitureUnits.fromBeu(5), true), "couldn't store 5 BEU of charge into a worn ring");
		helper.assertTrue(store.totalAmount() == InvestitureUnits.fromBeu(5), "worn ring should hold 5 BEU of charge");

		helper.assertTrue(FeruchemyCharge.adjust(player, IRON, -InvestitureUnits.fromBeu(5), true), "couldn't tap back the 5 BEU stored in a worn ring");
		helper.assertTrue(store.totalAmount() == 0, "worn ring should be empty after tapping it all");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void blankFeruchemistTapsAnyonesMetalmind(GameTestHelper helper)
	{
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		Manifestation aluminum = Manifestations.ManifestationTypes.FERUCHEMY.getManifestation(Metals.MetalType.ALUMINUM.getID());
		SpiritwebCapability.get(player).ifPresent(spiritweb ->
		{
			spiritweb.giveManifestation(Manifestations.ManifestationTypes.FERUCHEMY.getManifestation(IRON.getID()), 9);
			spiritweb.giveManifestation(aluminum, 9);
		});

		ItemStack strangersRing = ring(IRON);
		filled(strangersRing, Optional.of(UUID.randomUUID()), InvestitureUnits.fromBeu(1));
		player.setItemInHand(InteractionHand.MAIN_HAND, strangersRing);
		helper.assertFalse(FeruchemyCharge.adjust(player, IRON, -InvestitureUnits.fromBeu(0.1), true), "tapped a stranger's metalmind with an identity of their own");

		//storing identity leaves nothing to clash with the stranger's
		SpiritwebCapability.get(player).ifPresent(spiritweb -> spiritweb.setMode(aluminum, 1));
		helper.assertTrue(FeruchemyCharge.adjust(player, IRON, -InvestitureUnits.fromBeu(0.1), true), "a blank feruchemist couldn't tap a stranger's metalmind");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void ringHoldsKeyedAndUnkeyedAndSpendsKeyedFirst(GameTestHelper helper)
	{
		UUID me = UUID.randomUUID();
		ItemStack ring = ring(IRON);
		IInvestitureStore store = ((MetalmindItem) ring.getItem()).getStore(ring);
		InvestitureKey mine = FeruchemyCharge.key(IRON, Optional.of(me));
		InvestitureKey unkeyed = FeruchemyCharge.key(IRON, Optional.empty());

		helper.assertTrue(store.insert(mine, InvestitureUnits.fromBeu(3), false) > 0, "ring refused keyed charge");
		helper.assertTrue(store.insert(unkeyed, InvestitureUnits.fromBeu(2), false) > 0, "ring holding keyed charge refused unkeyed charge");

		ISpender spender = spender(helper, new AccessList().addIdentity(me).addPlanet(Planet.SCADRIAL), store);
		helper.assertTrue(InvestiturePayments.pay(spender, InvestitureUnits.fromBeu(2.5), key -> FeruchemyCharge.isChargeFor(key, IRON)), "couldn't tap 2.5 BEU from 5");
		helper.assertTrue(store.amountOf(mine) == InvestitureUnits.fromBeu(0.5), "keyed charge should be spent first");
		helper.assertTrue(store.amountOf(unkeyed) == InvestitureUnits.fromBeu(2), "unkeyed charge should be left untouched");
		helper.succeed();
	}

	private static ItemStack ring(Metals.MetalType metal)
	{
		return new ItemStack(FeruchemyItems.METAL_RINGS.get(metal).get());
	}

	private static IInvestitureStore filled(ItemStack stack, Optional<UUID> identity, long units)
	{
		IInvestitureStore store = ((MetalmindItem) stack.getItem()).getStore(stack);
		store.insert(FeruchemyCharge.key(IRON, identity), units, false);
		return store;
	}

	private static ISpender spender(GameTestHelper helper, AccessList access, IInvestitureStore... stores)
	{
		return new ISpender()
		{
			@Override
			public AccessList access()
			{
				return access;
			}

			@Override
			public List<IInvestitureStore> reachableStores()
			{
				return List.of(stores);
			}

			@Override
			public Level level()
			{
				return helper.getLevel();
			}

			@Override
			public Vec3 position()
			{
				return Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 2, 3)));
			}
		};
	}
}
