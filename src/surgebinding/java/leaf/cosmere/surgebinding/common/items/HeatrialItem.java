/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.items;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.fabrial.IInvestedDevice;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.investiture.Planet;
import leaf.cosmere.common.fabrial.FuelContext;
import leaf.cosmere.common.investiture.DeviceSpender;
import leaf.cosmere.common.items.InvestitureItemBase;
import leaf.cosmere.common.properties.PropTypes;
import leaf.cosmere.surgebinding.common.gems.GemData;
import leaf.cosmere.surgebinding.common.gems.GemForm;
import leaf.cosmere.surgebinding.common.gems.Gems;
import leaf.cosmere.surgebinding.common.gems.IGemLeak;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.RecipeType;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

//a flamespren in a ruby, framed in pewter so it gives off heat
//works as furnace fuel that's never used up, it pays light for each burn instead
public class HeatrialItem extends InvestitureItemBase implements IInvestedDevice, IGemLeak
{
	//holds what the small uncut ruby it's made from holds
	public static final long CAPACITY = Gems.capacity(new GemData(Roshar.Gemstone.RUBY, GemForm.UNCUT, Gems.SMALL_VOLUME));
	//as long as a burn of coal lasts per item smelted
	public static final int BURN_TICKS = 200;
	public static final long BURN_COST = InvestitureUnits.fromBeu(4);

	public HeatrialItem()
	{
		super(PropTypes.Items.ONE.get().rarity(Rarity.UNCOMMON));
	}

	@Override
	public long getInvestitureCapacity(ItemStack stack)
	{
		return CAPACITY;
	}

	@Override
	public boolean acceptsInvestiture(ItemStack stack, InvestitureKey key)
	{
		return Stormlight.isRosharan(key);
	}

	//the ruby still leaks like any gem
	@Override
	public long getLeakTicks(ItemStack stack, InvestitureKey key)
	{
		return 5 * 24000L;
	}

	@Override
	protected InvestitureKey getFilledKey(ItemStack stack)
	{
		return Stormlight.KEY;
	}

	@Override
	public boolean accepts(InvestitureKey key)
	{
		return Stormlight.isRosharan(key) || key.isPurified();
	}

	@Override
	public Set<Planet> planets()
	{
		return Set.of(Planet.ROSHAR);
	}

	//only fuel while it can pay for a burn
	@Override
	public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> recipeType)
	{
		boolean canPay = FuelContext.current()
				.map(burner -> spender(burner, stack).canPay(BURN_COST))
				//hoppers and slots ask with no furnace ticking
				.orElseGet(() -> usableAmount(stack) >= BURN_COST);
		return canPay ? BURN_TICKS : 0;
	}

	//only in a furnace, a crafting grid would otherwise hand back a copy
	@Override
	public boolean hasCraftingRemainingItem(ItemStack stack)
	{
		return FuelContext.current().isPresent();
	}

	//the furnace swaps its fuel for this, so the heatrial comes back having paid for the burn
	@Override
	public ItemStack getCraftingRemainingItem(ItemStack stack)
	{
		return FuelContext.current().map(burner ->
		{
			ItemStack paid = stack.copyWithCount(1);
			spender(burner, paid).pay(BURN_COST);
			return paid;
		}).orElse(ItemStack.EMPTY);
	}

	private DeviceSpender spender(FuelContext.Burner burner, ItemStack stack)
	{
		return new DeviceSpender(burner.level(), burner.pos(), this, List.of(getStore(stack)));
	}

	private long usableAmount(ItemStack stack)
	{
		return getStore(stack).contents().stream()
				.filter(stored -> accepts(stored.key()))
				.mapToLong(stored -> stored.amount())
				.sum();
	}
}
