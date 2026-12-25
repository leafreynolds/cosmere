/*
 * File updated ~ 23 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.gems.GemCut;
import leaf.cosmere.surgebinding.common.highstorm.StormLog;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;


public class SurgebindingDataComponents
{
	public static final DeferredRegister.DataComponents DATA_COMPONENTS =
			DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Surgebinding.MODID);

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> SHARD_DATA =
			DATA_COMPONENTS.registerComponentType(
					"shard_data",
					builder -> builder
							.persistent(CompoundTag.CODEC)
							.networkSynchronized(ByteBufCodecs.TRUSTED_COMPOUND_TAG));

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> BOND_DATA =
			DATA_COMPONENTS.registerComponentType(
					"bond_data",
					builder -> builder
							.persistent(CompoundTag.CODEC)
							.networkSynchronized(ByteBufCodecs.TRUSTED_COMPOUND_TAG));

	//how well a whole gem was cut, missing means fine
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<GemCut>> GEM_CUT =
			DATA_COMPONENTS.registerComponentType(
					"gem_cut",
					builder -> builder
							.persistent(GemCut.CODEC)
							.networkSynchronized(GemCut.STREAM_CODEC));

	//storms a stormwarden's ledger has logged
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<StormLog>> STORM_LOG =
			DATA_COMPONENTS.registerComponentType(
					"storm_log",
					builder -> builder
							.persistent(StormLog.CODEC)
							.networkSynchronized(StormLog.STREAM_CODEC));

	//reeds milked into a knobweed sap bottle so far, missing means full
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SAP_FILL =
			DATA_COMPONENTS.registerComponentType(
					"sap_fill",
					builder -> builder
							.persistent(ExtraCodecs.POSITIVE_INT)
							.networkSynchronized(ByteBufCodecs.VAR_INT));
}
