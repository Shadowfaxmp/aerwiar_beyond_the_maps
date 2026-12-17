package com.micah.aerwiar.config;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.micah.aerwiar.Aerwiar;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Parse and validate a complete candidate before publishing it to AI and worldgen threads. */
public final class MobConfigFile<T extends MobSettings> {
    private static final Gson JSON = new GsonBuilder()
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .setPrettyPrinting().create();

    private final Class<T> type;
    private final T defaults;
    private final JsonObject template;
    private volatile T current;

    public MobConfigFile(String id, Class<T> type) {
        this.type = type;
        String resource = "/defaults/" + Aerwiar.MODID + "/mobs/" + id + ".json";
        try (var stream = MobConfigFile.class.getResourceAsStream(resource)) {
            if (stream == null) throw new IllegalStateException("Missing bundled defaults " + resource);
            defaults = JSON.fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), type);
            template = JSON.toJsonTree(defaults).getAsJsonObject();
            current = defaults;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read bundled defaults " + resource, e);
        }
    }

    public T defaults() {
        return defaults;
    }

    public T get() {
        return current;
    }

    public void reload(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        JsonObject data = Files.notExists(file) ? new JsonObject() : read(file);
        boolean changed = merge(data, template, "");
        T candidate = JSON.fromJson(data, type);
        candidate.validate();
        if (changed) write(file, data);
        if (!candidate.equals(current)) current = candidate;
    }

    private static JsonObject read(Path file) throws IOException {
        try (JsonReader reader = new JsonReader(Files.newBufferedReader(file))) {
            // Use the strict reader. Gson.fromJson(Reader, ...) also accepts malformed JSON.
            JsonElement root = JSON.getAdapter(JsonElement.class).read(reader);
            if (!root.isJsonObject() || reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("Expected one JSON object");
            }
            return root.getAsJsonObject();
        }
    }

    // Match the shape of the typed defaults before Gson can coerce e.g. "false" or truncate 1.5 ticks.
    private static boolean merge(JsonObject data, JsonObject defaults, String prefix) {
        boolean changed = false;
        for (var field : defaults.entrySet()) {
            String name = field.getKey();
            String path = prefix + name;
            JsonElement expected = field.getValue();
            JsonElement value = data.get(name);
            if (value == null) {
                data.add(name, expected.deepCopy());
                changed = true;
            } else if (expected.isJsonObject()) {
                if (!value.isJsonObject()) throw new IllegalArgumentException(path + " must be an object");
                changed |= merge(value.getAsJsonObject(), expected.getAsJsonObject(), path + ".");
            } else if (expected.isJsonPrimitive()) {
                checkPrimitive(path, value, expected.getAsJsonPrimitive());
            } else if (expected.isJsonArray() && !value.isJsonArray()) {
                throw new IllegalArgumentException(path + " must be an array");
            }
        }
        return changed;
    }

    private static void checkPrimitive(String path, JsonElement value, JsonPrimitive sample) {
        if (!value.isJsonPrimitive() || sample.isBoolean() != value.getAsJsonPrimitive().isBoolean()
                || sample.isNumber() != value.getAsJsonPrimitive().isNumber()) {
            String type = sample.isBoolean() ? "boolean" : sample.isNumber() ? "number" : "string";
            throw new IllegalArgumentException(path + " must be a " + type);
        }
        // Gson serializes integral record components through JsonWriter.value(long).
        if (sample.isNumber() && (sample.getAsNumber() instanceof Long || sample.getAsNumber() instanceof Integer)) {
            try {
                value.getAsBigDecimal().intValueExact();
            } catch (ArithmeticException | NumberFormatException e) {
                throw new IllegalArgumentException(path + " must be a 32-bit integer");
            }
        }
    }

    private static void write(Path file, JsonObject data) throws IOException {
        Path temp = Files.createTempFile(file.getParent(), file.getFileName().toString(), ".tmp");
        try {
            Files.writeString(temp, JSON.toJson(data) + "\n");
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
