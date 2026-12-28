package com.akashiic.vitagenesis.structure;

import java.io.BufferedInputStream;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import com.akashiic.vitagenesis.VitaGenesis;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The structure files, template pools and loot tables of the current version of the game. They belong to Mojang and
 * are not part of this mod: the server takes them once from the official file of the game and keeps the few it needs.
 */
final class GameData implements Closeable {

    static final String VERSION = "26.4.1";
    private static final String URL = "https://piston-data.mojang.com/v1/objects/c51ee711a01fe08367403248f57ab6be85b372ac/client.jar";
    private static final String SHA1 = "c51ee711a01fe08367403248f57ab6be85b372ac";
    private static final int TIMEOUT = 30000;
    private static final String ROOT = "data/minecraft/";
    /** What is kept of the file of the game. */
    private static final String[] KEPT = { "structure/", "worldgen/template_pool/", "worldgen/processor_list/",
        "worldgen/structure/", "worldgen/structure_set/", "loot_table/", "trial_spawner/", "tags/block/", "tags/item/",
        "tags/enchantment/", "tags/worldgen/biome/" };
    /** Entry of the kept file that says it is complete. Its number goes up when more is kept. */
    private static final String COMPLETE = "vitagenesis-" + VERSION + "-2";

    private final ZipFile zip;
    private final Map<String, Template> templates = new HashMap<>();
    private final Map<String, Pool> pools = new HashMap<>();
    private final Map<String, Processors> processors = new HashMap<>();
    private final Map<String, JsonElement> json = new HashMap<>();
    private final Map<String, Set<String>> tags = new HashMap<>();
    private final Map<String, Integer> numbers = new HashMap<>();

    GameData(File file) throws IOException {
        this.zip = new ZipFile(file);
    }

    /**
     * Opens the kept files, and makes them first if they are missing: from {@code minecraft-26.4.1.jar} in the same
     * folder, or from the download server of the game.
     */
    static GameData open(File folder, boolean download) throws IOException {
        File kept = new File(folder, "minecraft-" + VERSION + ".zip");
        if (kept.isFile() && !complete(kept)) {
            VitaGenesis.LOG.warn("{} is not complete, making it again", kept);
            Files.delete(kept.toPath());
        }
        if (!kept.isFile()) {
            Files.createDirectories(folder.toPath());
            File jar = new File(folder, "minecraft-" + VERSION + ".jar");
            if (jar.isFile()) {
                check(jar);
                extract(jar, kept);
            } else if (download) {
                File temporary = new File(folder, "minecraft-" + VERSION + ".jar.part");
                try {
                    download(temporary);
                    check(temporary);
                    extract(temporary, kept);
                } finally {
                    Files.deleteIfExists(temporary.toPath());
                }
            } else {
                throw new IOException("neither " + kept + " nor " + jar + " exists and downloading is switched off");
            }
        }
        return new GameData(kept);
    }

    static boolean complete(File file) {
        try (ZipFile zip = new ZipFile(file)) {
            return zip.getEntry(COMPLETE) != null;
        } catch (IOException e) {
            return false;
        }
    }

    private static void download(File to) throws IOException {
        VitaGenesis.LOG.info("Downloading the structures of Minecraft {} from {} (once, 43 MB)", VERSION, URL);
        HttpURLConnection connection = (HttpURLConnection) new URL(URL).openConnection();
        connection.setConnectTimeout(TIMEOUT);
        connection.setReadTimeout(TIMEOUT);
        if (connection.getResponseCode() != HttpURLConnection.HTTP_OK)
            throw new IOException("HTTP " + connection.getResponseCode() + " from " + URL);
        try (InputStream in = connection.getInputStream(); OutputStream out = new FileOutputStream(to)) {
            copy(in, out);
        }
    }

    private static void check(File jar) throws IOException {
        MessageDigest sha1;
        try {
            sha1 = MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
        try (InputStream in = new FileInputStream(jar)) {
            byte[] buffer = new byte[1 << 16];
            for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) sha1.update(buffer, 0, n);
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : sha1.digest()) hex.append(String.format("%02x", b));
        if (!SHA1.contentEquals(hex))
            throw new IOException(jar + " is not the client of Minecraft " + VERSION + " (SHA-1 " + hex + ")");
    }

    /** Keeps the files that structures need. The result appears under its name only once it is whole. */
    static void extract(File jar, File to) throws IOException {
        File temporary = new File(to.getPath() + ".part");
        try (ZipInputStream in = new ZipInputStream(new BufferedInputStream(new FileInputStream(jar)));
            ZipOutputStream out = new ZipOutputStream(new FileOutputStream(temporary))) {
            for (ZipEntry e = in.getNextEntry(); e != null; e = in.getNextEntry()) {
                if (e.isDirectory() || !kept(e.getName())) continue;
                out.putNextEntry(new ZipEntry(e.getName()));
                copy(in, out);
                out.closeEntry();
            }
            out.putNextEntry(new ZipEntry(COMPLETE));
            out.closeEntry();
        }
        Files.move(temporary.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static boolean kept(String name) {
        if (!name.startsWith(ROOT)) return false;
        for (String prefix : KEPT) if (name.startsWith(prefix, ROOT.length())) return true;
        return false;
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[1 << 16];
        for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) out.write(buffer, 0, n);
    }

    @Override
    public void close() throws IOException {
        this.zip.close();
    }

    private InputStream stream(String path) throws IOException {
        ZipEntry entry = this.zip.getEntry(ROOT + path);
        if (entry == null) throw new IOException("Missing file of the game: " + path);
        return this.zip.getInputStream(entry);
    }

    /** @param path for example {@code loot_table/chests/ancient_city} */
    JsonElement json(String path) {
        return this.json.computeIfAbsent(path, p -> {
            try (InputStreamReader in = new InputStreamReader(this.stream(p + ".json"), StandardCharsets.UTF_8)) {
                return new JsonParser().parse(in);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    JsonObject object(String path) {
        return this.json(path)
            .getAsJsonObject();
    }

    boolean has(String path) {
        return this.zip.getEntry(ROOT + path + ".json") != null;
    }

    /**
     * The number of a structure among those of its step of the decoration, which its random numbers come from: they are
     * in the order of their names.
     *
     * @param structure the file in {@code worldgen/structure}
     */
    int number(String structure) {
        if (this.numbers.isEmpty()) {
            String folder = "worldgen/structure/";
            List<String> names = new ArrayList<>();
            for (ZipEntry entry : Collections.list(this.zip.entries())) {
                String name = entry.getName();
                if (name.startsWith(ROOT + folder) && name.endsWith(".json"))
                    names.add(name.substring(ROOT.length() + folder.length(), name.length() - ".json".length()));
            }
            Collections.sort(names);
            Map<String, Integer> next = new HashMap<>();
            for (String name : names) {
                String step = this.object(folder + name)
                    .get("step")
                    .getAsString();
                this.numbers.put(name, next.merge(step, 1, Integer::sum) - 1);
            }
        }
        return this.numbers.get(structure);
    }

    /** An empty one if the file does not exist: some pools of the game name files that it does not have. */
    Template template(String id) {
        return this.templates.computeIfAbsent(ModernState.plain(id), name -> {
            if (this.zip.getEntry(ROOT + "structure/" + name + ".nbt") == null) return new Template();
            try (InputStream in = this.stream("structure/" + name + ".nbt")) {
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                copy(in, bytes);
                return new Template(Nbt.read(bytes.toByteArray()));
            } catch (IOException e) {
                throw new IllegalStateException("Structure file " + name, e);
            }
        });
    }

    /** @return null for a pool that does not exist */
    Pool pool(String id) {
        String name = ModernState.plain(id);
        Pool pool = this.pools.get(name);
        if (pool == null && this.has("worldgen/template_pool/" + name)) {
            pool = new Pool(this, name, this.object("worldgen/template_pool/" + name));
            this.pools.put(name, pool);
        }
        return pool;
    }

    Processors processors(String id) {
        String name = ModernState.plain(id);
        Processors list = this.processors.get(name);
        if (list == null) {
            list = Processors.parse(this, this.json("worldgen/processor_list/" + name));
            this.processors.put(name, list);
        }
        return list;
    }

    /** The blocks of a name, a {@code #tag}, or a list of both. */
    Set<String> blocks(JsonElement json) {
        return this.members("block", json);
    }

    Set<String> members(String kind, JsonElement json) {
        Set<String> result = new LinkedHashSet<>();
        if (json.isJsonArray()) {
            for (JsonElement e : json.getAsJsonArray()) result.addAll(this.members(kind, e));
        } else if (json.isJsonObject()) {
            result.addAll(
                this.members(
                    kind,
                    json.getAsJsonObject()
                        .get("id")));
        } else {
            String name = json.getAsString();
            if (name.startsWith("#")) result.addAll(this.tag(kind, ModernState.plain(name.substring(1))));
            else result.add(ModernState.plain(name));
        }
        return result;
    }

    private Set<String> tag(String kind, String name) {
        String path = "tags/" + kind + "/" + name;
        Set<String> tag = this.tags.get(path);
        if (tag == null) {
            tag = this.members(
                kind,
                this.object(path)
                    .get("values"));
            this.tags.put(path, tag);
        }
        return tag;
    }
}
