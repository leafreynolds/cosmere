/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

/*
 * File created ~ 22 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.common.datamaps;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.api.Metals;
import leaf.cosmere.common.investiture.MetalStorage;

//metalmind definition for the feruchemy:metalmind data map (data/<pack>/data_maps/item/metalmind.json)
//nuggets is how much metal the item is made of, which is what it can store
public record MetalmindProperties(Metals.MetalType metal, int nuggets)
{
	//the bottom of each size tier, rings small, necklaces medium, bracelets large
	public static final int RING_NUGGETS = 8;

	public static final int NECKLACE_NUGGETS = 3 * MetalStorage.NUGGETS_PER_INGOT;

	public static final int BRACELET_NUGGETS = 6 * MetalStorage.NUGGETS_PER_INGOT;

	public static final Codec<MetalmindProperties> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Metals.MetalType.CODEC.fieldOf("metal").forGetter(MetalmindProperties::metal),
			Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("nuggets", RING_NUGGETS).forGetter(MetalmindProperties::nuggets)
	).apply(instance, MetalmindProperties::new));
}
