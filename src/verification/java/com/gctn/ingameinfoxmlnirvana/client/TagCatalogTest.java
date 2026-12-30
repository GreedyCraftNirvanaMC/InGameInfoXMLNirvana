package com.gctn.ingameinfoxmlnirvana.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import static com.gctn.ingameinfoxmlnirvana.InGameInfoXMLNirvana.ID;

public final class TagCatalogTest {
    private TagCatalogTest() {}

    private static BufferedReader reader(String path) {
        var stream = Objects.requireNonNull(TagCatalogTest.class.getResourceAsStream(path), path);
        return new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }

    public static void verify() throws IOException {
        // 清单取自原版 8bb2d1d 的 Tag*.register，避免在重构时丢掉别名或索引范围。
        if (Frame.skyDarkening(1, 0, 0) != 0 || Frame.skyDarkening(-1, 0, 0) != 11
                || Frame.skyDarkening(1, 1, 0) != 3 || Frame.skyDarkening(1, 1, 1) != 5
                || Frame.skyDarkening(0, 0, 0) != 5) {
            throw new AssertionError("Incorrect daylight or weather attenuation");
        }
        var tags = new TagCatalog().entries();
        List<String> actual = tags.stream().map(entry -> (entry.name() + " " + entry.category() + " "
                + entry.count() + " " + String.join(" ", entry.aliases())).strip()).sorted().toList();
        try (var lines = reader("/upstream-tags.txt")) {
            List<String> expected = lines.lines().toList();
            if (!expected.equals(actual)) {
                throw new AssertionError("Missing or changed tags: " + expected.stream().filter(s -> !actual.contains(s)).toList()
                        + ", new definitions: " + actual.stream().filter(s -> !expected.contains(s)).toList());
            }
        }
        for (String locale : List.of("en_us", "zh_cn")) {
            try (var input = reader("/assets/" + ID + "/lang/" + locale + ".json")) {
                JsonObject messages = JsonParser.parseReader(input).getAsJsonObject();
                for (var tag : tags) {
                    for (String key : List.of(ID + ".tag." + tag.name() + ".desc",
                            ID + ".tag.category." + tag.category() + ".name")) {
                        if (!messages.has(key) || messages.get(key).getAsString().isBlank()) {
                            throw new AssertionError("Missing " + locale + " translation: " + key);
                        }
                    }
                }
            }
        }
        int total = tags.stream().mapToInt(tag -> tag.count() + tag.aliases().size()).sum();
        System.out.println("Upstream tags verified: " + tags.size() + " definitions, " + total + " keys");
    }
}
