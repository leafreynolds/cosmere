package leaf.cosmere.allomancy.client.mists;

import leaf.cosmere.api.CosmereAPI;

import java.lang.reflect.Method;

//iris lookup by reflection
public final class MistIris
{
	private static final String API = "net.irisshaders.iris.api.v0.IrisApi";

	private static boolean looked;
	private static Object api;
	private static Method inUse;

	private MistIris()
	{
	}

	//checked every frame
	public static boolean shaderpackActive()
	{
		if (!looked)
		{
			looked = true;
			find();
		}
		if (inUse == null)
		{
			return false;
		}
		try
		{
			return (boolean) inUse.invoke(api);
		}
		catch (ReflectiveOperationException | RuntimeException e)
		{
			//stop asking after an api failure
			CosmereAPI.logger.warn("Iris api call failed, mists assume no shaderpack", e);
			inUse = null;
			return false;
		}
	}

	private static void find()
	{
		try
		{
			Class<?> type = Class.forName(API);
			api = type.getMethod("getInstance").invoke(null);
			inUse = type.getMethod("isShaderPackInUse");
		}
		catch (ClassNotFoundException e)
		{
			inUse = null;
		}
		catch (ReflectiveOperationException | RuntimeException e)
		{
			CosmereAPI.logger.warn("Iris found but its api could not be read", e);
			inUse = null;
		}
	}
}
