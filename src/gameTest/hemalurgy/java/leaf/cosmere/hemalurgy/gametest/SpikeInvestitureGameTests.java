/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.hemalurgy.gametest;

import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.investiture.Planet;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.investiture.FeruchemyCharge;
import leaf.cosmere.common.investiture.InvestitureClock;
import leaf.cosmere.common.investiture.PlayerSpender;
import leaf.cosmere.gametest.CurioTestHelper;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.hemalurgy.common.Hemalurgy;
import leaf.cosmere.hemalurgy.common.capabilities.HemalurgyItemCapabilities;
import leaf.cosmere.hemalurgy.common.items.HemalurgicSpikeItem;
import leaf.cosmere.hemalurgy.common.registries.HemalurgyDataComponents;
import leaf.cosmere.hemalurgy.common.registries.HemalurgyItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;

import java.util.Optional;
import java.util.UUID;

//a spike's hemalurgic and feruchemical charge share the one limit of its two ingots of metal
@GameTestHolder(Hemalurgy.MODID)
@PrefixGameTestTemplate(false)
public class SpikeInvestitureGameTests
{
	private static final Metals.MetalType METAL = Metals.MetalType.IRON;
	private static final InvestitureKey IRON_CHARGE = FeruchemyCharge.key(METAL, Optional.empty());

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void freshSpikeHolds12Beu(GameTestHelper helper)
	{
		ItemStack spike = spike();
		IInvestitureStore store = store(helper, spike);

		long expected = InvestitureUnits.fromBeu(12);
		helper.assertTrue(store.capacity() == expected, "fresh spike capacity should be 12 BEU, got " + InvestitureUnits.toBeu(store.capacity()));
		helper.assertTrue(store.insert(IRON_CHARGE, expected * 2, false) == expected, "fresh spike should take exactly 12 BEU of iron charge");
		helper.assertTrue(store.insert(FeruchemyCharge.key(Metals.MetalType.TIN, Optional.empty()), 1, true) == 0, "iron spike took tin charge");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void stolenPowerLeavesLessRoom(GameTestHelper helper)
	{
		ItemStack spike = spike();
		HemalurgicSpikeItem item = (HemalurgicSpikeItem) spike.getItem();

		//a full steal of 6 strength is 2 BEU
		item.Invest(spike, METAL, 6, UUID.randomUUID());
		IInvestitureStore store = store(helper, spike);

		long expected = InvestitureUnits.fromBeu(10);
		helper.assertTrue(store.capacity() == expected, "spike holding 2 BEU of stolen strength should have 10 BEU of room, got " + InvestitureUnits.toBeu(store.capacity()));
		helper.assertTrue(store.insert(IRON_CHARGE, expected * 2, false) == expected, "spike took more than the room stolen strength left");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void fullSpikeCantSteal(GameTestHelper helper)
	{
		ItemStack spike = spike();
		HemalurgicSpikeItem item = (HemalurgicSpikeItem) spike.getItem();
		IInvestitureStore store = store(helper, spike);
		store.insert(IRON_CHARGE, store.capacity(), false);

		helper.assertTrue(item.Invest(spike, METAL, 6, UUID.randomUUID()) == 0, "feruchemically full spike still took stolen strength");
		helper.assertFalse(item.hemalurgicIdentityExists(spike), "a failed steal still set the spike's identity");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void feruchemyStoresAndTapsThroughHeldSpike(GameTestHelper helper)
	{
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		//feruchemy connects the player to scadrial so they can tap scadrian charge
		SpiritwebCapability.get(player).ifPresent(spiritweb -> spiritweb.giveManifestation(Manifestations.ManifestationTypes.FERUCHEMY.getManifestation(METAL.getID()), 10));

		ItemStack spike = spike();
		((HemalurgicSpikeItem) spike.getItem()).Invest(spike, METAL, 6, UUID.randomUUID());
		player.setItemInHand(InteractionHand.MAIN_HAND, spike);
		IInvestitureStore store = store(helper, player.getMainHandItem());

		helper.assertTrue(FeruchemyCharge.adjust(player, METAL, InvestitureUnits.fromBeu(5), true), "couldn't store 5 BEU of iron charge into a held spike");
		helper.assertTrue(store.totalAmount() == InvestitureUnits.fromBeu(5), "spike should hold 5 BEU of charge, has " + InvestitureUnits.toBeu(store.totalAmount()));

		//the stolen 2 BEU leaves 16 BEU, and 5 is already in
		helper.assertFalse(FeruchemyCharge.adjust(player, METAL, InvestitureUnits.fromBeu(11) + 1, true), "stored past the room stolen strength left");
		helper.assertTrue(store.totalAmount() == InvestitureUnits.fromBeu(5), "a failed store still changed the spike");

		helper.assertTrue(FeruchemyCharge.adjust(player, METAL, -InvestitureUnits.fromBeu(5), true), "couldn't tap 5 BEU of iron charge back out of a held spike");
		helper.assertTrue(store.totalAmount() == 0, "spike should be empty after tapping, has " + InvestitureUnits.toBeu(store.totalAmount()));
		helper.assertFalse(FeruchemyCharge.adjust(player, METAL, -1, true), "tapped charge from an empty spike");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void feruchemyStoresAndTapsThroughWornSpike(GameTestHelper helper)
	{
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		SpiritwebCapability.get(player).ifPresent(spiritweb -> spiritweb.giveManifestation(Manifestations.ManifestationTypes.FERUCHEMY.getManifestation(METAL.getID()), 10));

		ItemStack worn = CurioTestHelper.equip(helper, player, "physical", spike());
		IInvestitureStore store = store(helper, worn);

		helper.assertTrue(FeruchemyCharge.adjust(player, METAL, InvestitureUnits.fromBeu(5), true), "couldn't store 5 BEU of iron charge into a worn spike");
		helper.assertTrue(store.totalAmount() == InvestitureUnits.fromBeu(5), "worn spike should hold 5 BEU of charge, has " + InvestitureUnits.toBeu(store.totalAmount()));

		helper.assertTrue(FeruchemyCharge.adjust(player, METAL, -InvestitureUnits.fromBeu(5), true), "couldn't tap 5 BEU of iron charge back out of a worn spike");
		helper.assertTrue(store.totalAmount() == 0, "worn spike should be empty after tapping");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void feruchemySpikeOpensItsVictimsMetalminds(GameTestHelper helper)
	{
		UUID victim = UUID.randomUUID();
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		SpiritwebCapability.get(player).ifPresent(spiritweb -> spiritweb.giveManifestation(Manifestations.ManifestationTypes.FERUCHEMY.getManifestation(METAL.getID()), 10));

		//the victim's own metalmind, keyed to them
		ItemStack victimsMind = spike();
		store(helper, victimsMind).insert(FeruchemyCharge.key(METAL, Optional.of(victim)), InvestitureUnits.fromBeu(1), false);
		player.getInventory().setItem(9, victimsMind);
		IInvestitureStore victimsStore = store(helper, victimsMind);

		helper.assertFalse(FeruchemyCharge.adjust(player, METAL, -InvestitureUnits.fromBeu(0.1), true), "tapped a stranger's keyed metalmind");

		//a spike of stolen allomancy carries no feruchemical identity
		ItemStack allomancySpike = spike();
		((HemalurgicSpikeItem) allomancySpike.getItem()).Invest(allomancySpike, "allomancy:" + METAL.getName(), 5, victim);
		CurioTestHelper.equip(helper, player, "physical", allomancySpike);
		helper.assertFalse(FeruchemyCharge.adjust(player, METAL, -InvestitureUnits.fromBeu(0.1), true), "an allomancy spike opened the victim's metalmind");

		//stolen steel feruchemy only opens the victim's steel charge, not their iron
		ItemStack steelSpike = spike();
		((HemalurgicSpikeItem) steelSpike.getItem()).Invest(steelSpike, FeruchemyCharge.powerId(Metals.MetalType.STEEL).toString(), 5, victim);
		CurioTestHelper.equip(helper, player, "physical", steelSpike);
		helper.assertFalse(FeruchemyCharge.adjust(player, METAL, -InvestitureUnits.fromBeu(0.1), true), "a steel feruchemy spike opened the victim's iron metalmind");

		ItemStack feruchemySpike = spike();
		((HemalurgicSpikeItem) feruchemySpike.getItem()).Invest(feruchemySpike, FeruchemyCharge.powerId(METAL).toString(), 5, victim);
		CurioTestHelper.equip(helper, player, "physical", feruchemySpike);
		helper.assertTrue(FeruchemyCharge.adjust(player, METAL, -InvestitureUnits.fromBeu(0.1), true), "a feruchemy spike didn't open its victim's metalmind");
		helper.assertTrue(victimsStore.totalAmount() == InvestitureUnits.fromBeu(0.9), "tap didn't come from the victim's metalmind");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void allomancySpikeConnectsToScadrial(GameTestHelper helper)
	{
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.assertFalse(new PlayerSpender(player).access().planets().contains(Planet.SCADRIAL), "a player with no powers started connected to scadrial");

		ItemStack spike = spike();
		((HemalurgicSpikeItem) spike.getItem()).Invest(spike, "allomancy:" + METAL.getName(), 5, UUID.randomUUID());
		ItemStack worn = CurioTestHelper.equip(helper, player, "physical", spike);

		//a mock player never ticks, so apply the worn spike's powers the way curios does each tick
		SlotContext slot = new SlotContext("physical", player, 0, false, true);
		player.getAttributes().addTransientAttributeModifiers(CuriosApi.getAttributeModifiers(slot, ResourceLocation.fromNamespaceAndPath("curios", "physical/0"), worn));

		helper.assertTrue(new PlayerSpender(player).access().planets().contains(Planet.SCADRIAL), "a stolen allomantic power didn't connect its wearer to scadrial");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void stolenPowersFadeToHalfOutsideABody(GameTestHelper helper)
	{
		ItemStack spike = spike();
		HemalurgicSpikeItem item = (HemalurgicSpikeItem) spike.getItem();
		item.Invest(spike, METAL, 8, UUID.randomUUID());
		store(helper, spike).insert(IRON_CHARGE, InvestitureUnits.fromBeu(5), false);
		long now = InvestitureClock.now();

		helper.assertTrue(Math.abs(item.getHemalurgicStrength(spike, METAL) - 8) < 0.01, "a fresh steal should be at full strength");

		//half a day out loses a quarter, a day or more loses half
		spike.set(HemalurgyDataComponents.SPIKE_REMOVED_AT.get(), now - 12000);
		helper.assertTrue(Math.abs(item.getHemalurgicStrength(spike, METAL) - 6) < 0.01, "half a day out should leave 6 of 8, left " + item.getHemalurgicStrength(spike, METAL));
		spike.set(HemalurgyDataComponents.SPIKE_REMOVED_AT.get(), now - 100000);
		helper.assertTrue(Math.abs(item.getHemalurgicStrength(spike, METAL) - 4) < 0.01, "a spike should hold at half after the first day");

		//feruchemical charge in a spike never leaks
		helper.assertTrue(store(helper, spike).totalAmount() == InvestitureUnits.fromBeu(5), "feruchemical charge leaked from a spike");

		//in a body it stops fading
		item.enterBody(spike);
		helper.assertFalse(spike.has(HemalurgyDataComponents.SPIKE_REMOVED_AT.get()), "a worn spike is still on the leak clock");
		helper.assertTrue(Math.abs(item.getHemalurgicStrength(spike, METAL) - 4) < 0.01, "entering a body should keep what was left");
		helper.succeed();
	}

	//the spike cap comes from the core factory list, for our spikes and data map ones alike
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void spikeCapComesFromFactory(GameTestHelper helper)
	{
		helper.assertTrue(HemalurgyItemCapabilities.getSpike(spike()) != null, "a spike has no spike cap");
		helper.assertTrue(HemalurgyItemCapabilities.getSpike(new ItemStack(Items.DIRT)) == null, "dirt got a spike cap");
		helper.succeed();
	}

	private static ItemStack spike()
	{
		return new ItemStack(HemalurgyItems.METAL_SPIKE.get(METAL).get());
	}

	private static IInvestitureStore store(GameTestHelper helper, ItemStack stack)
	{
		IInvestitureStore store = CosmereItemCapabilities.getInvestitureStore(stack);
		if (store == null)
		{
			helper.fail("spike has no investiture store");
		}
		return store;
	}
}
