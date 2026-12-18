/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.items;

import leaf.cosmere.api.investiture.IInvestitureBehavior;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.investiture.StoredInvestiture;
import leaf.cosmere.api.text.TextHelper;
import leaf.cosmere.common.investiture.ItemInvestitureStore;
import leaf.cosmere.common.investiture.PlayerSpender;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.EnchantmentNames;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

//items that hold investiture, shown in BEU
public abstract class InvestitureItemBase extends BaseItem implements IInvestitureBehavior
{
	public InvestitureItemBase(Properties prop)
	{
		super(prop);
	}

	//what a creative tab full version is filled with
	protected abstract InvestitureKey getFilledKey(ItemStack stack);

	public ItemInvestitureStore getStore(ItemStack stack)
	{
		return new ItemInvestitureStore(stack, this);
	}

	//in InvestitureUnits
	public long getStored(ItemStack stack)
	{
		return getStore(stack).totalAmount();
	}

	public long getCapacity(ItemStack stack)
	{
		return getStore(stack).capacity();
	}

	public void addFilled(CreativeModeTab.Output output)
	{
		ItemStack full = new ItemStack(this);
		getStore(full).insert(getFilledKey(full), getStore(full).capacity(), false);
		output.accept(full);
	}

	@Override
	public int getEntityLifespan(ItemStack itemStack, Level world)
	{
		return Integer.MAX_VALUE;
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flagIn)
	{
		List<StoredInvestiture> contents = getStore(stack).contents();
		if (contents.isEmpty())
		{
			return;
		}

		InvestitureKey key = contents.get(0).key();
		if (key.identity().isPresent() || isKeyable(stack))
		{
			MutableComponent name = identityName(key).withStyle(ChatFormatting.LIGHT_PURPLE);
			tooltip.add(Component.literal("Identity: ")
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)
					.append(name));
		}
		tooltip.add(TextHelper.createText(String.format("%s/%s BEU", InvestitureUnits.format(getStored(stack)), InvestitureUnits.format(getCapacity(stack)))).withStyle(ChatFormatting.GRAY));
	}

	//whether what this holds can be keyed to someone
	protected boolean isKeyable(ItemStack stack)
	{
		return false;
	}

	//read owner name of stuff you can access
	//everyone else sees it scrambled
	@OnlyIn(Dist.CLIENT)
	private static MutableComponent identityName(InvestitureKey key)
	{
		if (key.identity().isEmpty())
		{
			return Component.literal("Unkeyed");
		}
		Minecraft mc = Minecraft.getInstance();
		UUID identity = key.identity().get();
		if (mc.player != null && canRead(mc.player, key))
		{
			return Component.literal(playerName(mc, identity));
		}
		return Component.literal(EnchantmentNames.getInstance().getRandomName(mc.font, 16).getString());
	}

	@OnlyIn(Dist.CLIENT)
	private static boolean canRead(Player player, InvestitureKey key)
	{
		InvestitureKey anyPlanet = new InvestitureKey(key.shards(), Optional.empty(), key.identity(), key.power());
		return new PlayerSpender(player).access().canAccess(anyPlanet);
	}

	//the client only knows names of players who are online
	//todo decide if storing names really matters much?
	@OnlyIn(Dist.CLIENT)
	private static String playerName(Minecraft mc, UUID identity)
	{
		if (mc.player != null && mc.player.getUUID().equals(identity))
		{
			return mc.player.getName().getString();
		}
		PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(identity);
		return info == null ? "Unknown" : info.getProfile().getName();
	}

	@Override
	public boolean isBarVisible(@NotNull ItemStack stack)
	{
		return getStored(stack) > 0;
	}

	@Override
	public int getBarWidth(@NotNull ItemStack stack)
	{
		return getBarWidth(getStored(stack), getCapacity(stack));
	}

	@Override
	public int getBarColor(@NotNull ItemStack stack)
	{
		return getBarColour(getStored(stack), getCapacity(stack));
	}

	@Override
	public boolean isFoil(@NotNull ItemStack stack)
	{
		return getStored(stack) > 0;
	}
}
