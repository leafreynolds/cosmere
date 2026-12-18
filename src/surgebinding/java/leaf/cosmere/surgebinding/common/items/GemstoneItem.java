/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.items;

import leaf.cosmere.api.IHasGemType;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.common.items.InvestitureItemBase;
import leaf.cosmere.surgebinding.common.gems.*;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;

//spheres, uncut stones and whole cut gems,
//charging and drawing light live in GemEventHandler
public class GemstoneItem extends InvestitureItemBase implements IHasGemType, IGemItem, IGemLeak
{
	private final GemData gemData;

	public GemstoneItem(GemData gemData, Properties properties)
	{
		super(properties);
		this.gemData = gemData;
	}

	@Override
	public GemData getGemData()
	{
		return gemData;
	}

	@Override
	public long getInvestitureCapacity(ItemStack stack)
	{
		return GemRules.INSTANCE.getInvestitureCapacity(stack);
	}

	@Override
	public long getLeakTicks(ItemStack stack, InvestitureKey key)
	{
		return GemRules.INSTANCE.getLeakTicks(stack, key);
	}

	@Override
	public boolean acceptsInvestiture(ItemStack stack, InvestitureKey key)
	{
		return Stormlight.isRosharan(key);
	}

	@Override
	protected InvestitureKey getFilledKey(ItemStack stack)
	{
		return Stormlight.KEY;
	}

	@Override
	public Roshar.Gemstone getGemType()
	{
		return gemData.gem();
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flagIn)
	{
		if (gemData.form() == GemForm.CUT)
		{
			String cut = Gems.cutOf(stack).getSerializedName();
			tooltip.add(Component.translatable("tooltip.surgebinding.gem_cut." + cut).withStyle(ChatFormatting.GRAY));
		}
		super.appendHoverText(stack, context, tooltip, flagIn);
	}
}
