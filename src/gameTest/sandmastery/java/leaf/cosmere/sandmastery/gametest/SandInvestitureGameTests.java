/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.gametest;

import leaf.cosmere.api.investiture.AccessList;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.investiture.ISpender;
import leaf.cosmere.api.investiture.Planet;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.investiture.InvestitureClock;
import leaf.cosmere.common.investiture.InvestiturePayments;
import leaf.cosmere.common.registry.CosmereDataComponents;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.investiture.SandCharge;
import leaf.cosmere.sandmastery.common.items.QidoItem;
import leaf.cosmere.sandmastery.common.items.sandpouch.SandpouchItemHandler;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import leaf.cosmere.sandmastery.common.registries.SandmasteryDataComponents;
import leaf.cosmere.sandmastery.common.registries.SandmasteryItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(Sandmastery.MODID)
@PrefixGameTestTemplate(false)
public class SandInvestitureGameTests
{
	private static final long LAYER = SandCharge.UNITS_PER_LAYER;

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void chargedSandTurnsBlackInTwoDays(GameTestHelper helper)
	{
		ItemStack pouch = pouch(8, 0);
		IInvestitureStore pouchStore = CosmereItemCapabilities.getInvestitureStore(pouch);
		pouchStore.insert(SandCharge.KEY, 4 * LAYER, false);
		long now = InvestitureClock.now();

		pouch.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), now - SandCharge.LEAK_TICKS + 1);
		helper.assertTrue(pouchStore.totalAmount() == 4 * LAYER, "pouch sand went black early");
		pouch.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), now - SandCharge.LEAK_TICKS);
		helper.assertTrue(pouchStore.totalAmount() == 0, "pouch sand still charged after two days");

		ItemStack jar = new ItemStack(SandmasteryItems.SAND_JAR_ITEM.get());
		SandmasteryItems.SAND_JAR_ITEM.get().fill(jar);
		IInvestitureStore jarStore = CosmereItemCapabilities.getInvestitureStore(jar);
		jar.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), now - SandCharge.LEAK_TICKS);
		helper.assertTrue(jarStore.totalAmount() == 0, "jar sand still charged after two days");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void pouchMenuAgreesWithTheLeak(GameTestHelper helper)
	{
		ItemStack pouch = pouch(16, 16);
		SandpouchItemHandler handler = new SandpouchItemHandler(pouch);
		pouch.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), InvestitureClock.now() - SandCharge.LEAK_TICKS);
		helper.assertTrue(handler.getChargedLayers() == 0, "the pouch menu still shows charge that leaked away");

		handler.insertItem(SandpouchItemHandler.SLOT_INPUT, new ItemStack(SandmasteryBlocks.TALDAIN_WHITE_SAND_LAYER.asItem(), 2), false);
		helper.assertTrue(handler.getChargedLayers() == 2, "fresh charged sand should count, has " + handler.getChargedLayers());
		helper.assertTrue(CosmereItemCapabilities.getInvestitureStore(pouch).totalAmount() == 2 * LAYER, "ribbons can't draw the fresh charge");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void pouchCapacityFollowsLayers(GameTestHelper helper)
	{
		ItemStack pouch = pouch(16, 4);
		IInvestitureStore store = CosmereItemCapabilities.getInvestitureStore(pouch);
		helper.assertTrue(store != null, "pouch has no investiture store");

		helper.assertTrue(store.capacity() == 16 * LAYER, "expected room for 16 layers, got " + store.capacity() / LAYER);
		helper.assertTrue(store.amountOf(SandCharge.KEY) == 4 * LAYER, "expected 4 charged layers, got " + store.amountOf(SandCharge.KEY) / LAYER);

		//charge only goes in whole layers
		helper.assertTrue(store.insert(SandCharge.KEY, 3 * LAYER + LAYER / 2, false) == 3 * LAYER, "a part layer was charged");
		helper.assertTrue(pouch.get(SandmasteryDataComponents.CHARGED_SAND_LAYERS.get()) == 7, "charged layers didn't follow the insert");

		//taking sand out shrinks the store with it
		pouch.set(SandmasteryDataComponents.SAND_LAYERS.get(), 5);
		helper.assertTrue(store.capacity() == 5 * LAYER, "capacity didn't follow the layer count");
		helper.assertTrue(store.totalAmount() == 5 * LAYER, "more charge than sand to hold it");

		helper.assertFalse(store.accepts(SandCharge.KEY.purified()), "pouch took charge that isn't taldain's");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sandPaysFromPouch(GameTestHelper helper)
	{
		ItemStack pouch = pouch(8, 8);
		IInvestitureStore pouchStore = CosmereItemCapabilities.getInvestitureStore(pouch);
		helper.assertTrue(pouchStore != null, "pouch has no investiture store");

		//off taldain's connection the sand is no use
		helper.assertFalse(InvestiturePayments.pay(spender(helper, new AccessList(), pouchStore), LAYER, SandCharge::isSandCharge), "paid without a connection to taldain");

		ISpender taldaini = spender(helper, new AccessList().addPlanet(Planet.TALDAIN), pouchStore);

		//a pouch only gives whole layers, so a part layer can't be paid from it, and a failed payment takes nothing
		helper.assertFalse(InvestiturePayments.pay(taldaini, LAYER / 2, SandCharge::isSandCharge), "paid half a layer from a pouch");
		helper.assertTrue(pouchStore.totalAmount() == 8 * LAYER, "a failed payment took something");

		helper.assertTrue(InvestiturePayments.pay(taldaini, 3 * LAYER, SandCharge::isSandCharge), "couldn't pay 3 layers from 8");
		helper.assertTrue(pouch.get(SandmasteryDataComponents.CHARGED_SAND_LAYERS.get()) == 5, "pouch should have 5 charged layers left");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void qidoHoldsWaterNotInvestiture(GameTestHelper helper)
	{
		QidoItem qidoItem = SandmasteryItems.QIDO_ITEM.get();
		ItemStack qido = qidoItem.getFilledQido(1f);
		helper.assertTrue(CosmereItemCapabilities.getInvestitureStore(qido) == null, "qido is an investiture store");
		helper.assertFalse(qido.has(CosmereDataComponents.STORED_INVESTITURE.get()), "qido stores investiture");

		helper.assertTrue(qidoItem.getWater(qido) == qidoItem.getMaxWater(qido), "filled qido isn't full");
		qidoItem.setWater(qido, 1234);
		helper.assertTrue(qidoItem.getWater(qido) == 1234, "qido lost its water");
		qidoItem.setWater(qido, qidoItem.getMaxWater(qido) + 1);
		helper.assertTrue(qidoItem.getWater(qido) == qidoItem.getMaxWater(qido), "qido overfilled");
		helper.succeed();
	}

	private static ItemStack pouch(int layers, int charged)
	{
		ItemStack pouch = new ItemStack(SandmasteryItems.SAND_POUCH_ITEM.get());
		pouch.set(SandmasteryDataComponents.SAND_LAYERS.get(), layers);
		pouch.set(SandmasteryDataComponents.CHARGED_SAND_LAYERS.get(), charged);
		return pouch;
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
				return Vec3.ZERO;
			}
		};
	}
}
