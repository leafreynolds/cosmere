/*
 * File updated ~ 23 - 8 - 2026 ~ Leaf
 */

/*
 * File created ~ 22 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.common.datamaps;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.api.Metals;
import leaf.cosmere.common.investiture.MetalStorage;

//spike definition for the hemalurgy:spike data map (data/<pack>/data_maps/item/spike.json)
//nuggets is how much metal the item is made of, which is what it can hold
public record SpikeProperties(Metals.MetalType metal, int nuggets)
{
	//two ingots, the same as a crafted spike
	public static final int SPIKE_NUGGETS = 2 * MetalStorage.NUGGETS_PER_INGOT;

	public static final Codec<SpikeProperties> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Metals.MetalType.CODEC.fieldOf("metal").forGetter(SpikeProperties::metal),
			Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("nuggets", SPIKE_NUGGETS).forGetter(SpikeProperties::nuggets)
	).apply(instance, SpikeProperties::new));
}
