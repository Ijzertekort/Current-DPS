package com.currentdps;

import com.sun.jdi.Bootstrap;
import com.sun.jdi.ReferenceType;
import com.sun.jdi.VirtualMachine;
import com.sun.jdi.connect.AttachingConnector;
import com.sun.jdi.connect.Connector;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * Connects to a running RuneLite JVM launched with {@code .\gradlew.bat runDebug} (JDWP on 127.0.0.1:5005)
 * and hot-swaps changed {@code com.currentdps.*} classes using standard JVM RedefineClasses.
 */
public class HotSwapClient
{
	private static final String DEFAULT_HOST = "127.0.0.1";
	private static final String DEFAULT_PORT = "5005";
	private static final String BASE_PACKAGE_PREFIX = "com.currentdps.";

	public static void main(String[] args) throws Exception
	{
		if (args.length < 2)
		{
			System.err.println("Usage: HotSwapClient <classesDir> <hashFile> [port]");
			System.exit(1);
		}

		Path classesDir = Paths.get(args[0]);
		Path hashFile = Paths.get(args[1]);
		String port = args.length >= 3 ? args[2] : DEFAULT_PORT;

		if (!Files.isDirectory(classesDir))
		{
			System.err.println("Classes directory not found: " + classesDir);
			System.exit(1);
		}

		Properties previousHashes = loadHashes(hashFile);
		Map<String, byte[]> allClassBytes = new HashMap<>();
		Map<String, String> currentHashes = new HashMap<>();

		try (Stream<Path> walk = Files.walk(classesDir))
		{
			walk.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".class"))
				.forEach(p ->
				{
					try
					{
						String rel = classesDir.relativize(p).toString();
						String className = rel.substring(0, rel.length() - 6)
							.replace(File.separatorChar, '.')
							.replace('/', '.');
						if (!className.startsWith(BASE_PACKAGE_PREFIX))
						{
							return;
						}
						byte[] bytes = Files.readAllBytes(p);
						String hash = sha256(bytes);
						currentHashes.put(className, hash);
						if (!hash.equals(previousHashes.getProperty(className)))
						{
							allClassBytes.put(className, bytes);
						}
					}
					catch (Exception e)
					{
						throw new RuntimeException(e);
					}
				});
		}

		// Record-only mode (used right before runDebug launches so baseline hashes are captured)
		if ("--record-baseline".equals(port))
		{
			saveHashes(hashFile, currentHashes);
			System.out.println("Recorded HotSwap baseline for " + currentHashes.size() + " classes.");
			return;
		}

		if (allClassBytes.isEmpty())
		{
			System.out.println("HotSwap: no changed classes to reload.");
			return;
		}

		VirtualMachine vm = attach(DEFAULT_HOST, port);
		try
		{
			if (!vm.canRedefineClasses())
			{
				System.err.println("Target JVM does not support class redefinition.");
				System.exit(1);
			}

			Map<ReferenceType, byte[]> toRedefine = new HashMap<>();
			for (Map.Entry<String, byte[]> entry : allClassBytes.entrySet())
			{
				List<ReferenceType> loaded = vm.classesByName(entry.getKey());
				for (ReferenceType ref : loaded)
				{
					toRedefine.put(ref, entry.getValue());
				}
			}

			if (toRedefine.isEmpty())
			{
				System.out.println("HotSwap: none of the " + allClassBytes.size() + " changed classes are loaded in the running JVM yet.");
				saveHashes(hashFile, currentHashes);
				return;
			}

			try
			{
				vm.redefineClasses(toRedefine);
				saveHashes(hashFile, currentHashes);
				System.out.println("HotSwap SUCCESS: reloaded " + toRedefine.size() + " class(es):");
				for (ReferenceType ref : toRedefine.keySet())
				{
					System.out.println("  - " + ref.name());
				}
			}
			catch (UnsupportedOperationException e)
			{
				System.err.println("HotSwap rejected by JVM (schema change such as added/removed fields, methods, or annotations): " + e.getMessage());
				System.err.println("Please restart RuneLite with .\\gradlew.bat runDebug to apply this change.");
				System.exit(2);
			}
		}
		finally
		{
			vm.dispose();
		}
	}

	private static VirtualMachine attach(String host, String port) throws Exception
	{
		AttachingConnector socketConnector = Bootstrap.virtualMachineManager()
			.attachingConnectors()
			.stream()
			.filter(c -> "com.sun.jdi.SocketAttach".equals(c.name()))
			.findFirst()
			.orElseThrow(() -> new IllegalStateException("SocketAttach JDI connector not found"));

		Map<String, Connector.Argument> params = socketConnector.defaultArguments();
		params.get("hostname").setValue(host);
		params.get("port").setValue(port);
		if (params.containsKey("timeout"))
		{
			params.get("timeout").setValue("3000");
		}

		return socketConnector.attach(params);
	}

	private static Properties loadHashes(Path file)
	{
		Properties props = new Properties();
		if (Files.isRegularFile(file))
		{
			try (FileInputStream in = new FileInputStream(file.toFile()))
			{
				props.load(in);
			}
			catch (Exception ignored)
			{
			}
		}
		return props;
	}

	private static void saveHashes(Path file, Map<String, String> hashes) throws Exception
	{
		Properties props = new Properties();
		props.putAll(hashes);
		Files.createDirectories(file.getParent());
		try (FileOutputStream out = new FileOutputStream(file.toFile()))
		{
			props.store(out, "Current DPS HotSwap class hashes");
		}
	}

	private static String sha256(byte[] data) throws Exception
	{
		MessageDigest md = MessageDigest.getInstance("SHA-256");
		return Base64.getEncoder().encodeToString(md.digest(data));
	}
}
