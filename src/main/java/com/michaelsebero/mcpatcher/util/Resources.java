package com.michaelsebero.mcpatcher.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.AbstractResourcePack;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Resource-pack access shared by every feature: existence checks, properties and image loading,
 * listing files below a directory across all active packs, and OptiFine-style path resolution.
 */
public final class Resources {

    private static final FieldRef DEFAULT_PACKS =
            new FieldRef(Minecraft.class, "defaultResourcePacks", "field_110449_ao");
    private static final FieldRef PACK_FILE =
            new FieldRef(AbstractResourcePack.class, "resourcePackFile", "field_110597_b");

    private Resources() {
    }

    public static IResourceManager manager() {
        return Minecraft.getMinecraft().getResourceManager();
    }

    public static boolean exists(@Nullable ResourceLocation location) {
        if (location == null) {
            return false;
        }
        try (IResource ignored = manager().getResource(location)) {
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** @return the properties file, or {@code null} if it does not exist or cannot be read */
    @Nullable
    public static Properties properties(ResourceLocation location) {
        try (IResource resource = manager().getResource(location);
             Reader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
            Properties properties = new Properties();
            properties.load(reader);
            Properties trimmed = new Properties();
            for (String key : properties.stringPropertyNames()) {
                trimmed.setProperty(key.trim(), properties.getProperty(key).trim());
            }
            MCPLog.debug("Loaded {}", location);
            return trimmed;
        } catch (FileNotFoundException e) {
            return null;
        } catch (IOException | RuntimeException e) {
            MCPLog.warn("Cannot read {}: {}", location, e.toString());
            return null;
        }
    }

    /** @return the image, or {@code null} if it does not exist or cannot be decoded */
    @Nullable
    public static BufferedImage image(ResourceLocation location) {
        try (IResource resource = manager().getResource(location);
             InputStream in = resource.getInputStream()) {
            return TextureUtil.readBufferedImage(in);
        } catch (FileNotFoundException e) {
            return null;
        } catch (IOException | RuntimeException e) {
            MCPLog.warn("Cannot read image {}: {}", location, e.toString());
            return null;
        }
    }

    /** @return the UTF-8 text of the resource, or {@code null} if missing */
    @Nullable
    public static String text(ResourceLocation location) {
        try (IResource resource = manager().getResource(location);
             InputStream in = resource.getInputStream()) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** All resource packs that may contribute files: the defaults (vanilla, mods) and the selected ones. */
    public static List<IResourcePack> activePacks() {
        List<IResourcePack> packs = new ArrayList<>();
        Object defaults = DEFAULT_PACKS.get(Minecraft.getMinecraft());
        if (defaults instanceof List) {
            for (Object pack : (List<?>) defaults) {
                if (pack instanceof IResourcePack) {
                    packs.add((IResourcePack) pack);
                }
            }
        }
        ResourcePackRepository repository = Minecraft.getMinecraft().getResourcePackRepository();
        for (ResourcePackRepository.Entry entry : repository.getRepositoryEntries()) {
            packs.add(entry.getResourcePack());
        }
        IResourcePack server = repository.getServerResourcePack();
        if (server != null) {
            packs.add(server);
        }
        return packs;
    }

    /**
     * Lists every file below {@code assets/<namespace>/<directory>} whose name ends with
     * {@code suffix}, in all active packs and namespaces. Duplicates are reported once.
     */
    public static List<ResourceLocation> list(String directory, String suffix) {
        String dir = directory.endsWith("/") ? directory : directory + "/";
        Set<ResourceLocation> found = new LinkedHashSet<>();
        for (IResourcePack pack : activePacks()) {
            if (!(pack instanceof AbstractResourcePack)) {
                continue;
            }
            Object file = PACK_FILE.get(pack);
            if (!(file instanceof File)) {
                continue;
            }
            File root = (File) file;
            try {
                if (root.isDirectory()) {
                    listFolder(root, dir, suffix, found);
                } else if (root.isFile()) {
                    listZip(root, dir, suffix, found);
                }
            } catch (IOException | RuntimeException e) {
                MCPLog.warn("Cannot list {} in pack {}: {}", dir, pack.getPackName(), e.toString());
            }
        }
        return new ArrayList<>(found);
    }

    private static void listFolder(File root, String dir, String suffix, Set<ResourceLocation> found) {
        File[] namespaces = new File(root, "assets").listFiles(File::isDirectory);
        if (namespaces == null) {
            return;
        }
        for (File namespace : namespaces) {
            File base = new File(namespace, dir);
            if (base.isDirectory()) {
                walk(base, dir, namespace.getName(), suffix, found);
            }
        }
    }

    private static void walk(File folder, String path, String namespace, String suffix, Set<ResourceLocation> found) {
        File[] children = folder.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            String childPath = path + child.getName();
            if (child.isDirectory()) {
                walk(child, childPath + "/", namespace, suffix, found);
            } else if (childPath.endsWith(suffix)) {
                add(namespace, childPath, found);
            }
        }
    }

    private static void listZip(File file, String dir, String suffix, Set<ResourceLocation> found) throws IOException {
        try (ZipFile zip = new ZipFile(file)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (entry.isDirectory() || !name.startsWith("assets/") || !name.endsWith(suffix)) {
                    continue;
                }
                int slash = name.indexOf('/', 7);
                if (slash < 0) {
                    continue;
                }
                String namespace = name.substring(7, slash);
                String path = name.substring(slash + 1);
                if (path.startsWith(dir)) {
                    add(namespace, path, found);
                }
            }
        }
    }

    private static void add(String namespace, String path, Set<ResourceLocation> found) {
        try {
            found.add(new ResourceLocation(namespace, path));
        } catch (RuntimeException ignored) {
            // invalid characters in the name: not addressable through the resource manager anyway
        }
    }

    /** @return the directory of a resource path including the trailing slash, e.g. {@code optifine/ctm/} */
    public static String directoryOf(String path) {
        int slash = path.lastIndexOf('/');
        return slash < 0 ? "" : path.substring(0, slash + 1);
    }

    /** @return the file name without directory and extension */
    public static String baseName(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(0, dot);
    }

    /**
     * Resolves a path written in an OptiFine properties file.
     * <ul>
     *     <li>{@code namespace:path} selects another namespace;</li>
     *     <li>{@code ~/x} means {@code optifine/x};</li>
     *     <li>{@code ./x} and plain names without {@code /} are relative to the properties file;</li>
     *     <li>anything else is a full path inside the namespace.</li>
     * </ul>
     *
     * @param extension appended if the name has no extension (e.g. {@code .png}), or {@code null}
     */
    public static ResourceLocation resolve(String value, ResourceLocation propertiesFile, @Nullable String extension) {
        String path = value.trim().replace('\\', '/');
        String namespace = propertiesFile.getNamespace();
        int colon = path.indexOf(':');
        if (colon > 0) {
            namespace = path.substring(0, colon);
            path = path.substring(colon + 1);
        }
        if (path.startsWith("~/")) {
            path = "optifine/" + path.substring(2);
        } else if (path.startsWith("./")) {
            path = directoryOf(propertiesFile.getPath()) + path.substring(2);
        } else if (path.indexOf('/') < 0) {
            path = directoryOf(propertiesFile.getPath()) + path;
        }
        if (path.startsWith("/")) {
            path = path.substring(1);
        }
        if (extension != null && baseName(path).equals(path.substring(path.lastIndexOf('/') + 1))) {
            path = path + extension;
        }
        return new ResourceLocation(namespace, path);
    }

    /** {@code textures/entity/pig/pig.png} with index 3 becomes {@code textures/entity/pig/pig3.png}. */
    public static ResourceLocation withIndex(ResourceLocation location, int index) {
        String path = location.getPath();
        int dot = path.lastIndexOf('.');
        int slash = path.lastIndexOf('/');
        if (dot <= slash) {
            return new ResourceLocation(location.getNamespace(), path + index);
        }
        return new ResourceLocation(location.getNamespace(), path.substring(0, dot) + index + path.substring(dot));
    }

    /** Inserts {@code suffix} before the extension: {@code pig.png} + {@code _e} becomes {@code pig_e.png}. */
    public static ResourceLocation withSuffix(ResourceLocation location, String suffix) {
        String path = location.getPath();
        int dot = path.lastIndexOf('.');
        int slash = path.lastIndexOf('/');
        if (dot <= slash) {
            return new ResourceLocation(location.getNamespace(), path + suffix);
        }
        return new ResourceLocation(location.getNamespace(), path.substring(0, dot) + suffix + path.substring(dot));
    }
}
