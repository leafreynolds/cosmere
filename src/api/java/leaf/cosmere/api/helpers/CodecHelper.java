/*
 * File updated ~ 8 - 10 - 2022 ~ Leaf
 */

package leaf.cosmere.api.helpers;

import com.mojang.serialization.Codec;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class CodecHelper
{
	public static Codec<List<Vec3>> Vec3ListCodec = Codec.list(Vec3.CODEC);

}
