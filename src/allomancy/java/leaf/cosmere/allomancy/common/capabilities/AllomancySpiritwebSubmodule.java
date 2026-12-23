/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.allomancy.common.capabilities;

import com.mojang.blaze3d.vertex.PoseStack;
import leaf.cosmere.allomancy.client.gui.AllomancySpiritwebMenu;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.allomancy.common.datamaps.AllomancyDataMaps;
import leaf.cosmere.allomancy.common.items.MetalVialItem;
import leaf.cosmere.allomancy.common.manifestation.*;
import leaf.cosmere.allomancy.common.registries.AllomancyAttributes;
import leaf.cosmere.allomancy.common.registries.AllomancyItems;
import leaf.cosmere.allomancy.common.registries.AllomancyManifestations;
import leaf.cosmere.allomancy.common.utils.SteelFlightHelper;
import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.ISpiritwebSubmodule;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.helpers.CompoundNBTHelper;
import leaf.cosmere.api.helpers.DrawHelper;
import leaf.cosmere.api.helpers.PlayerHelper;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.client.gui.SpiritwebRegistry;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.registration.impl.AttributeRegistryObject;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class AllomancySpiritwebSubmodule implements ISpiritwebSubmodule
{
	final String INGESTED_KEY = "ingested_metals";
	final String PEWTER_DELAYED_DAMAGE_KEY = "pewter_delayed_damage";
	private CompoundTag moduleTag = null;

	//metals ingested
	public final Map<Metals.MetalType, Integer> METALS_INGESTED =
			Arrays.stream(EnumUtils.METAL_TYPES)
					.collect(EnumUtils.toEnumMap(Metals.MetalType.class, type -> 0));

	private float pewterDelayedDamage = 0;

	// steelflight stuff
	private boolean steelFlightActive = false;
	private boolean steelFlightPushing = false;
	private Vec3 steelFlightDesiredDir = Vec3.ZERO;
	private final List<Vec3> steelFlightBlockAnchors = new ArrayList<>();
	private final List<Integer> steelFlightEntityAnchors = new ArrayList<>();
	private int steelFlightWeight = 1;

	public static AllomancySpiritwebSubmodule getSubmodule(ISpiritweb data)
	{
		return (AllomancySpiritwebSubmodule) data.getSubmodule(Manifestations.ManifestationTypes.ALLOMANCY);
	}

	@Override
	public void tickClient(ISpiritweb spiritweb)
	{
		//todo fix this, why am I only calling apply effect tick on the client for iron/steel?

		//Iron allomancy
		{
			AllomancyIronSteel iron = (AllomancyIronSteel) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.IRON).get();
			final boolean ironActive = iron.isActive(spiritweb);

			if (ironActive && !iron.isCompounding(spiritweb))
			{
				iron.applyEffectTick(spiritweb);
			}
		}

		//steel allomancy
		{
			AllomancyIronSteel steel = (AllomancyIronSteel) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.STEEL).get();
			final boolean steelActive = steel.isActive(spiritweb);

			if (steelActive && !steel.isCompounding(spiritweb))
			{
				steel.applyEffectTick(spiritweb);
			}
		}

		//tin allomancy
		{
			AllomancyTin tin = (AllomancyTin) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.TIN).get();
			final boolean tinActive = tin.isActive(spiritweb);

			if (tinActive && !tin.isCompounding(spiritweb))
			{
				tin.applyEffectTick(spiritweb);
			}
		}

		//brass allomancy
		{
			AllomancyBrass brass = (AllomancyBrass) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.BRASS).get();
			final boolean brassActive = brass.isActive(spiritweb);

			if (brassActive && !brass.isCompounding(spiritweb))
			{
				brass.applyEffectTick(spiritweb);
			}
		}

		//zinc allomancy
		{
			AllomancyZinc zinc = (AllomancyZinc) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.ZINC).get();
			final boolean zincActive = zinc.isActive(spiritweb);

			if (zincActive && !zinc.isCompounding(spiritweb))
			{
				zinc.applyEffectTick(spiritweb);
			}
		}
	}

	@Override
	public void tickServer(ISpiritweb spiritweb)
	{
		//tick metals
		if (spiritweb.getLiving().tickCount % 1200 == 0)
		{
			//metals can't stay in your system forever, y'know?
			for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
			{
				Integer metalIngestAmount = METALS_INGESTED.get(metalType);
				if (metalIngestAmount > 0)
				{
					//todo decide how and when we poison the user for eating large amounts of metal, that sure ain't safe champ.
					//even if the user is immune to metal poisoning, it's still not safe to eat a bunch of metal.
					//IIRC, it's safe until you start to digest it, that's why Kelsier recommends Vin burns off all her metals before sleeping. -Rose
					//^^ To that effect, maybe have a counter that increments up when you have a metal ingested and increments slightly slower down over time when burning or faster when empty. When it's too high the player gets worse and worse? -Rose

					//todo, decide what's appropriate for reducing ingested metal amounts
					METALS_INGESTED.put(metalType, metalIngestAmount - 1);
				}
			}
		}
	}

	@Override
	public void deserialize(ISpiritweb spiritweb)
	{
		final CompoundTag compoundTag = spiritweb.getCompoundTag();

		CompoundTag ingestedMetals;// = compoundTag.getCompound("ingested_metals");

		moduleTag = CompoundNBTHelper.getOrCreate(compoundTag, Allomancy.MODID);

		//backwards compat, todo remove later in 1.20+ port
		if (compoundTag.contains(INGESTED_KEY))
		{
			ingestedMetals = compoundTag.getCompound(INGESTED_KEY);
		}
		else
		{
			ingestedMetals = CompoundNBTHelper.getOrCreate(moduleTag, INGESTED_KEY);
		}

		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			final String metalKey = metalType.getName();
			if (ingestedMetals.contains(metalKey))
			{
				final int ingestedMetalAmount = ingestedMetals.getInt(metalKey);
				METALS_INGESTED.put(metalType, ingestedMetalAmount);
			}
			else
			{
				METALS_INGESTED.put(metalType, 0);
			}
		}

		pewterDelayedDamage = CompoundNBTHelper.getFloat(moduleTag, PEWTER_DELAYED_DAMAGE_KEY, 0f);
	}

	@Override
	public void serialize(ISpiritweb spiritweb)
	{
		final CompoundTag compoundTag = spiritweb.getCompoundTag();
		moduleTag = CompoundNBTHelper.getOrCreate(compoundTag, Allomancy.MODID);

		//replace old ingested tag with new one
		final CompoundTag ingestedMetals = new CompoundTag();
		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			final Integer ingestedMetalAmount = METALS_INGESTED.get(metalType);
			if (ingestedMetalAmount > 0)
			{
				ingestedMetals.putInt(metalType.getName(), ingestedMetalAmount);
			}
		}

		//todo remove in 1.20+ port
		//remove old ingested tag if exists
		if (compoundTag.contains(INGESTED_KEY))
		{
			compoundTag.remove(INGESTED_KEY);
		}

		//put it in the new place
		moduleTag.put(INGESTED_KEY, ingestedMetals);
		moduleTag.putFloat(PEWTER_DELAYED_DAMAGE_KEY, pewterDelayedDamage);

		compoundTag.put(Allomancy.MODID, moduleTag);
	}

	@Override
	public void resetOnDeath(ISpiritweb spiritweb)
	{
		pewterDelayedDamage = 0f;
		clearSteelFlight();
	}

	@Override
	public void drainInvestiture(ISpiritweb data, double strength)
	{
		//for the purpose of allomantic aluminum and chromium, we're going to drain all the metals from the user.
		// I realise it doesn't quite fit for a-duralumin

		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			int ingestedMetalAmount = getIngestedMetal(metalType);

			//if metal exists
			if (ingestedMetalAmount > 0)
			{
				//drain metals that are actively being burned
				if (data.canTickManifestation(Manifestations.ManifestationTypes.ALLOMANCY.getManifestation(metalType.getID())))
				{
					final int amountToAdjust =
							ingestedMetalAmount > 30 ? (ingestedMetalAmount / 2) : ingestedMetalAmount;
					adjustIngestedMetal(
							metalType,
							-amountToAdjust, //take amount away
							true);

				}
			}
		}
	}

	@Override
	public void renderWorldEffects(ISpiritweb spiritweb, RenderLevelStageEvent event)
	{
		AllomancyTin tinAllomancy = (AllomancyTin) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.TIN).get();
		PoseStack viewModelStack = event.getPoseStack();

		//iron/steel lines and block highlights are rendered by IronSteelRenderer at AFTER_LEVEL
		if (spiritweb.hasManifestation(tinAllomancy))
		{
			viewModelStack.last().pose().get(event.getPoseStack().last().pose());   // not sure that get() is right here

			Minecraft.getInstance().getProfiler().push("cosmere-getDrawSoundIndicator");
			DrawHelper.drawSquareAtPoint(viewModelStack, Color.WHITE, AllomancyTin.getTinSoundList(), spiritweb.getLiving().getEyePosition());
			Minecraft.getInstance().getProfiler().pop();
		}
	}

	@Override
	public void GiveStartingItem(Player player)
	{
		ItemStack itemStack = new ItemStack(AllomancyItems.METAL_VIAL.get());
		for (int i = 0; i < 16; i++)
		{
			MetalVialItem.addMetals(itemStack, i, 1);
		}
		PlayerHelper.addItem(player, itemStack);
	}

	@Override
	public void GiveStartingItem(Player player, Manifestation manifestation)
	{
		if (manifestation instanceof AllomancyManifestation allomancyManifestation)
		{
			ItemStack itemStack = new ItemStack(AllomancyItems.METAL_VIAL.get());
			MetalVialItem.addMetals(itemStack, allomancyManifestation.getMetalType().getID(), 16);
			PlayerHelper.addItem(player, itemStack);
		}
	}

	@Override
	public List<Holder<Attribute>> getPowers()
	{
		return AllomancyAttributes.ALLOMANCY_ATTRIBUTES.values().stream()
				.map((AttributeRegistryObject::getHolder)).collect(Collectors.toList());
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void registerMenu()
	{
		SpiritwebCapability.get(Minecraft.getInstance().player).ifPresent((spiritweb) ->
		{
			if (spiritweb.hasManifestationOfType(Manifestations.ManifestationTypes.ALLOMANCY))
			{
				SpiritwebRegistry.getInstance().register(Manifestations.ManifestationTypes.ALLOMANCY, AllomancySpiritwebMenu::new);
			}
		});
	}

	public int getIngestedMetal(Metals.MetalType metalType)
	{
		return METALS_INGESTED.get(metalType);
	}

	public boolean adjustIngestedMetal(Metals.MetalType metalType, int amountToAdjust, boolean doAdjust)
	{
		int ingestedMetal = getIngestedMetal(metalType);

		final int newValue = Math.min(ingestedMetal + amountToAdjust, AllomancyConfigs.SERVER.MAX_INGESTIBLE_METAL.get() * AllomancyDataMaps.secondsPerNugget(metalType));
		if (newValue >= 0)
		{
			if (doAdjust)
			{
				METALS_INGESTED.put(metalType, newValue);
			}

			return true;
		}

		return false;
	}

	public float getPewterDelayedDamage()
	{
		return pewterDelayedDamage;
	}

	public void setPewterDelayedDamage(float pewterDelayedDamage)
	{
		this.pewterDelayedDamage = pewterDelayedDamage;
	}

	public boolean isSteelFlightActive()
	{
		return steelFlightActive;
	}

	public boolean isSteelFlightPushing()
	{
		return steelFlightActive && steelFlightPushing;
	}

	public Vec3 getSteelFlightDesiredDir()
	{
		return steelFlightDesiredDir;
	}

	public List<Vec3> getSteelFlightBlockAnchors()
	{
		return steelFlightBlockAnchors;
	}

	public List<Integer> getSteelFlightEntityAnchors()
	{
		return steelFlightEntityAnchors;
	}

	public int getSteelFlightWeight()
	{
		return steelFlightWeight;
	}

	public void setSteelFlightState(
			boolean active,
			boolean pushing,
			Vec3 desiredDir,
			List<Vec3> blockAnchors,
			List<Integer> entityAnchors,
			int weight)
	{
		this.steelFlightActive = active;
		this.steelFlightPushing = active && pushing;
		this.steelFlightDesiredDir = (active && pushing && SteelFlightHelper.isFinite(desiredDir)) ? desiredDir : Vec3.ZERO;
		this.steelFlightBlockAnchors.clear();
		this.steelFlightEntityAnchors.clear();
		if (active && pushing)
		{
			int blockLimit = Math.min(blockAnchors.size(), SteelFlightHelper.MAX_SYNCED_ANCHORS);
			for (int i = 0; i < blockLimit; i++)
			{
				Vec3 anchor = blockAnchors.get(i);
				if (SteelFlightHelper.isFinite(anchor))
				{
					this.steelFlightBlockAnchors.add(anchor);
				}
			}
			int entityLimit = Math.min(entityAnchors.size(), SteelFlightHelper.MAX_SYNCED_ANCHORS);
			for (int i = 0; i < entityLimit; i++)
			{
				this.steelFlightEntityAnchors.add(entityAnchors.get(i));
			}
		}
		this.steelFlightWeight = Math.max(1, weight);
	}

	public void clearSteelFlight()
	{
		this.steelFlightActive = false;
		this.steelFlightPushing = false;
		this.steelFlightDesiredDir = Vec3.ZERO;
		this.steelFlightBlockAnchors.clear();
		this.steelFlightEntityAnchors.clear();
		this.steelFlightWeight = 1;
	}
}
