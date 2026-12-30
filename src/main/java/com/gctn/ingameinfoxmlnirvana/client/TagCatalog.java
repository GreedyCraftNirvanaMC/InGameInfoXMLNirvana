package com.gctn.ingameinfoxmlnirvana.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

final class TagCatalog {
    record Entry(String category, String name, int count, List<String> aliases) {
        String displayName() {
            return count == 1 ? name : name + "[0.." + (count - 1) + "]";
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Map<String, Function<Frame, ?>> readers = new HashMap<>();

    TagCatalog() {
        ClientTags.register(this);
        PlayerTags.register(this);
        WorldTags.register(this);
    }

    List<Entry> entries() {
        return List.copyOf(entries);
    }

    String read(String key, Frame frame) {
        var reader = readers.get(key);
        return reader == null ? null : String.valueOf(reader.apply(frame));
    }

    Group group(String name) {
        return new Group(name);
    }

    final class Group {
        private final String name;

        Group(String name) {
            this.name = name;
        }

        void add(String key, Function<Frame, ?> reader, String... aliases) {
            entries.add(new Entry(name, key, 1, List.of(aliases)));
            register(key, reader);
            for (String alias : aliases) register(alias, reader);
        }

        void indexed(String key, int count, BiFunction<Frame, Integer, ?> reader) {
            entries.add(new Entry(name, key, count, List.of()));
            for (int i = 0; i < count; i++) {
                int index = i;
                register(key + i, frame -> reader.apply(frame, index));
            }
        }

        private void register(String key, Function<Frame, ?> reader) {
            if (readers.putIfAbsent(key, reader) != null) throw new IllegalStateException("Duplicate tag " + key);
        }
    }
}
