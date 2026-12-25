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
	private static Method shadowPass;

	private MistIris()
	{
	}

	private static void ensureLooked()
	{
		if (!looked)
		{
			looked = true;
			find();
		}
	}

	//checked every frame
	public static boolean shaderpackActive()
	{
		ensureLooked();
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

	public static boolean renderingShadowPass()
	{
		ensureLooked();
		if (shadowPass == null)
		{
			return false;
		}
		try
		{
			return (boolean) shadowPass.invoke(api);
		}
		catch (ReflectiveOperationException | RuntimeException e)
		{
			CosmereAPI.logger.warn("Iris shadow pass check failed, mists assume main pass", e);
			shadowPass = null;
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
			try
			{
				shadowPass = type.getMethod("isRenderingShadowPass");
			}
			catch (NoSuchMethodException ignored)
			{
				shadowPass = null;
			}
		}
		catch (ClassNotFoundException e)
		{
			inUse = null;
			shadowPass = null;
		}
		catch (ReflectiveOperationException | RuntimeException e)
		{
			CosmereAPI.logger.warn("Iris found but its api could not be read", e);
			inUse = null;
			shadowPass = null;
		}
	}
}
