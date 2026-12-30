package com.gctn.ingameinfoxmlnirvana.layout;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class Layout {
    private final Map<Alignment, List<List<Expression>>> groups = new EnumMap<>(Alignment.class);

    void add(Alignment anchor, List<Expression> line) {
        groups.computeIfAbsent(anchor, key -> new ArrayList<>()).add(List.copyOf(line));
    }

    public List<List<Expression>> lines(Alignment anchor) {
        return groups.getOrDefault(anchor, List.of());
    }

    public boolean isEmpty() {
        return groups.isEmpty();
    }
}
