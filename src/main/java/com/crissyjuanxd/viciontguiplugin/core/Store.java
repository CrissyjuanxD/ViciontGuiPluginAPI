package com.crissyjuanxd.viciontguiplugin.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/** Los archivos del plugin. Se escribe en otro hilo y siempre a un archivo aparte antes de reemplazar, para no dejar uno a medias. */
public final class Store {
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeNulls().create();
    private static final int TRASH_MAX = 60;

    private final Plugin plugin;
    private final Path root;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> new Thread(r, "ViciontGuis-guardado"));

    public Store(Plugin plugin) {
        this.plugin = plugin;
        root = plugin.getDataFolder().toPath();
    }

    public JsonObject read(String file) {
        Path p = root.resolve(file);
        if (!Files.isRegularFile(p)) return null;
        try {
            JsonObject o = J.parse(Files.readString(p));
            if (o == null) plugin.getLogger().warning("No se pudo leer " + file + ": no es un JSON válido. Se deja como está y no se usa.");
            return o;
        } catch (IOException e) {
            plugin.getLogger().warning("No se pudo leer " + file + ": " + e.getMessage());
            return null;
        }
    }

    /** Todos los .json de una carpeta, por su nombre sin la extensión. */
    public Map<String, JsonObject> readAll(String folder) {
        Map<String, JsonObject> out = new LinkedHashMap<>();
        Path dir = root.resolve(folder);
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(p -> p.toString().endsWith(".json")).sorted().forEach(p -> {
                String name = p.getFileName().toString();
                JsonObject o = read(folder + "/" + name);
                if (o != null) out.put(name.substring(0, name.length() - 5), o);
            });
        } catch (IOException e) {
            plugin.getLogger().warning("No se pudo leer la carpeta " + folder + ": " + e.getMessage());
        }
        return out;
    }

    public void write(String file, JsonObject o) {
        String text = PRETTY.toJson(o);
        writer.execute(() -> put(file, text.getBytes(StandardCharsets.UTF_8)));
    }

    public void writeBytes(String file, byte[] data) {
        writer.execute(() -> put(file, data));
    }

    public byte[] readBytes(String file) {
        try {
            Path p = root.resolve(file);
            return Files.isRegularFile(p) ? Files.readAllBytes(p) : null;
        } catch (IOException e) {
            plugin.getLogger().warning("No se pudo leer " + file + ": " + e.getMessage());
            return null;
        }
    }

    private void put(String file, byte[] data) {
        Path p = root.resolve(file), temp = p.resolveSibling(p.getFileName() + ".tmp");
        try {
            Files.createDirectories(p.getParent());
            Files.write(temp, data);
            Files.move(temp, p, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            plugin.getLogger().severe("No se pudo guardar " + file + ": " + e.getMessage());
        }
    }

    /** Antes de borrar o pisar algo hecho a mano, la versión anterior se guarda en papelera/. */
    public void trash(String file) {
        writer.execute(() -> {
            Path p = root.resolve(file), dir = root.resolve("papelera");
            if (!Files.isRegularFile(p)) return;
            try {
                Files.createDirectories(dir);
                Files.copy(p, dir.resolve(System.currentTimeMillis() + "-" + file.replace('/', '-')), StandardCopyOption.REPLACE_EXISTING);
                try (Stream<Path> old = Files.list(dir)) {
                    var list = old.sorted().toList();
                    for (int i = 0; i < list.size() - TRASH_MAX; i++) Files.deleteIfExists(list.get(i));
                }
            } catch (IOException e) {
                plugin.getLogger().warning("No se pudo copiar " + file + " a la papelera: " + e.getMessage());
            }
        });
    }

    public void delete(String file) {
        writer.execute(() -> {
            try {
                Files.deleteIfExists(root.resolve(file));
            } catch (IOException e) {
                plugin.getLogger().warning("No se pudo borrar " + file + ": " + e.getMessage());
            }
        });
    }

    /** Espera a que termine de guardarse todo. */
    public void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(15, TimeUnit.SECONDS)) plugin.getLogger().severe("Quedaron archivos sin guardar.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
