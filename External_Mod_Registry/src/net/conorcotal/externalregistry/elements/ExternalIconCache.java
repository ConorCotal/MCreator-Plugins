package net.conorcotal.externalregistry.elements;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

final class ExternalIconCache {
	private static final Map<Path, ImageIcon> ICONS = new java.util.concurrent.ConcurrentHashMap<>();
	private static final System.Logger LOG = System.getLogger(ExternalIconCache.class.getName());

	private ExternalIconCache() {
	}

	static ImageIcon loadCached(File workspaceCacheDir, String registryName) {
		if (!RegistryId.isValid(registryName))
			return null;

		Path icon = cacheFile(workspaceCacheDir, registryName);
		if (!Files.isRegularFile(icon))
			return null;

		return ICONS.computeIfAbsent(icon, path -> new ImageIcon(path.toString()));
	}

	static File fetch(File workspaceFolder, File workspaceModsFolder, File workspaceCacheDir, String registryName)
			throws IOException {
		if (!RegistryId.isValid(registryName))
			throw new IOException("Enter a valid registry ID in namespace:path format.");

		Path target = cacheFile(workspaceCacheDir, registryName);
		if (Files.isRegularFile(target) && ImageIO.read(target.toFile()) != null)
			return target.toFile();

		List<Path> jars = discoverJars(workspaceFolder, workspaceModsFolder);
		if (jars.isEmpty())
			throw new IOException("No dependency JAR files were found in the workspace or Gradle caches.");

		BufferedImage image = null;
		int unreadableJars = 0;
		for (Path jarPath : jars) {
			try (JarFile jar = new JarFile(jarPath.toFile())) {
				image = findIcon(jar, registryName);
				if (image != null)
					break;
			} catch (IOException exception) {
				unreadableJars++;
				LOG.log(System.Logger.Level.WARNING, "Skipping unreadable dependency JAR: " + jarPath, exception);
			}
		}

		if (image == null) {
			String message = "No item/block texture was found for " + registryName
					+ " in the workspace dependency JARs.";
			if (unreadableJars > 0)
				message += " " + unreadableJars + " unreadable JAR file(s) were skipped; see the MCreator log.";
			throw new IOException(message);
		}

		Files.createDirectories(target.getParent());
		Path temporary = Files.createTempFile(target.getParent(), "external-icon-", ".png");
		try {
			if (!ImageIO.write(image, "png", temporary.toFile()))
				throw new IOException("The item texture could not be saved as PNG.");
			try {
				Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
						StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException exception) {
				Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temporary);
		}

		ICONS.remove(target);
		return target.toFile();
	}

	private static Path cacheFile(File workspaceCacheDir, String registryName) {
		return workspaceCacheDir.toPath()
				.resolve("external-registry-icons").resolve(sha256(registryName) + ".png");
	}

	private static List<Path> discoverJars(File workspaceFolder, File workspaceModsFolder) throws IOException {
		String userHome = System.getProperty("user.home");
		List<Path> roots = List.of(
				workspaceModsFolder.toPath(),
				workspaceFolder.toPath().resolve("run").resolve("mods"),
				workspaceFolder.toPath().resolve("mods"),
				workspaceFolder.toPath().resolve("libs"),
				workspaceFolder.toPath().resolve(".gradle").resolve("caches")
						.resolve("modules-2").resolve("files-2.1"),
				Paths.get(userHome, ".gradle", "caches", "modules-2", "files-2.1"),
				Paths.get(userHome, ".mcreator", "gradle", "caches", "modules-2", "files-2.1")
		);

		LinkedHashSet<Path> jars = new LinkedHashSet<>();
		IOException scanFailure = null;
		for (Path root : roots) {
			if (!Files.isDirectory(root))
				continue;
			try (Stream<Path> paths = Files.find(root, 24,
					(path, attributes) -> attributes.isRegularFile()
							&& isArchive(path))) {
				paths.forEach(jars::add);
			} catch (IOException exception) {
				scanFailure = exception;
				LOG.log(System.Logger.Level.WARNING, "Could not scan dependency folder: " + root, exception);
			}
		}

		if (jars.isEmpty() && scanFailure != null)
			throw scanFailure;
		return new ArrayList<>(jars);
	}

	private static boolean isArchive(Path path) {
		String fileName = path.getFileName().toString().toLowerCase(Locale.ROOT);
		return fileName.endsWith(".jar") || fileName.endsWith(".zip");
	}

	private static BufferedImage findIcon(JarFile jar, String registryName) throws IOException {
		int separator = registryName.indexOf(':');
		String namespace = registryName.substring(0, separator);
		String path = registryName.substring(separator + 1);

		BufferedImage directItem = readImage(jar, "assets/" + namespace + "/textures/item/" + path + ".png");
		if (directItem != null)
			return directItem;

		BufferedImage directBlock = readImage(jar, "assets/" + namespace + "/textures/block/" + path + ".png");
		if (directBlock != null)
			return directBlock;

		BufferedImage modelIcon = findModelIcon(jar, namespace, "item/" + path, new HashSet<>(), 0);
		if (modelIcon != null)
			return modelIcon;

		return findModelIcon(jar, namespace, "block/" + path, new HashSet<>(), 0);
	}

	private static BufferedImage findModelIcon(JarFile jar, String namespace, String modelPath,
			Set<String> visited, int depth) throws IOException {
		String modelId = namespace + ":" + modelPath;
		if (depth > 4 || !visited.add(modelId))
			return null;

		JarEntry modelEntry = jar.getJarEntry("assets/" + namespace + "/models/" + modelPath + ".json");
		if (modelEntry == null)
			return null;

		JsonObject model;
		try (Reader reader = new InputStreamReader(jar.getInputStream(modelEntry), StandardCharsets.UTF_8)) {
			JsonElement parsed = JsonParser.parseReader(reader);
			if (!parsed.isJsonObject())
				return null;
			model = parsed.getAsJsonObject();
		} catch (com.google.gson.JsonParseException exception) {
			LOG.log(System.Logger.Level.WARNING, "Could not parse item model: " + modelId, exception);
			return null;
		}

		JsonObject textures = model.has("textures") && model.get("textures").isJsonObject()
				? model.getAsJsonObject("textures") : new JsonObject();
		for (String key : List.of("layer0", "layer1", "all", "particle")) {
			if (!textures.has(key) || !textures.get(key).isJsonPrimitive())
				continue;
			String texture = resolveTexture(textures, textures.get(key).getAsString(), new HashSet<>());
			if (texture != null) {
				BufferedImage image = readTexture(jar, namespace, texture);
				if (image != null)
					return image;
			}
		}

		if (model.has("parent") && model.get("parent").isJsonPrimitive()) {
			ResourceLocation parent = parseLocation(namespace, model.get("parent").getAsString());
			return findModelIcon(jar, parent.namespace, parent.path, visited, depth + 1);
		}
		return null;
	}

	private static String resolveTexture(JsonObject textures, String value, Set<String> visited) {
		if (!value.startsWith("#"))
			return value;

		String key = value.substring(1);
		if (!visited.add(key) || !textures.has(key) || !textures.get(key).isJsonPrimitive())
			return null;
		return resolveTexture(textures, textures.get(key).getAsString(), visited);
	}

	private static BufferedImage readTexture(JarFile jar, String defaultNamespace, String texture) throws IOException {
		ResourceLocation location = parseLocation(defaultNamespace, texture);
		String path = location.path.startsWith("textures/") ? location.path : "textures/" + location.path;
		if (!path.endsWith(".png"))
			path += ".png";
		return readImage(jar, "assets/" + location.namespace + "/" + path);
	}

	private static BufferedImage readImage(JarFile jar, String entryName) throws IOException {
		JarEntry entry = jar.getJarEntry(entryName);
		if (entry == null)
			return null;
		try (InputStream input = jar.getInputStream(entry)) {
			return ImageIO.read(input);
		}
	}

	private static ResourceLocation parseLocation(String defaultNamespace, String value) {
		int separator = value.indexOf(':');
		if (separator < 0)
			return new ResourceLocation(defaultNamespace, value);
		return new ResourceLocation(value.substring(0, separator), value.substring(separator + 1));
	}

	private static String sha256(String value) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
			StringBuilder result = new StringBuilder(digest.length * 2);
			for (byte valueByte : digest)
				result.append(String.format(Locale.ROOT, "%02x", valueByte & 0xff));
			return result.toString();
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available", exception);
		}
	}

	private record ResourceLocation(String namespace, String path) {
	}
}
