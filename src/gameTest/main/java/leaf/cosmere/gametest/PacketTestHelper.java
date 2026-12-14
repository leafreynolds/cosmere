package leaf.cosmere.gametest;

import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public final class PacketTestHelper
{
	private PacketTestHelper()
	{
	}

	//writes the packet the way the network would and reads it back, it should come out the same with nothing left over
	public static <T> void assertRoundTrips(GameTestHelper helper, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, T packet)
	{
		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
		codec.encode(buffer, packet);
		T decoded = codec.decode(buffer);
		helper.assertTrue(decoded.equals(packet), packet.getClass().getSimpleName() + " came back different: " + decoded);
		helper.assertTrue(buffer.readableBytes() == 0, packet.getClass().getSimpleName() + " left " + buffer.readableBytes() + " bytes unread");
	}
}
