package com.gctn.ingameinfoxmlnirvana.layout;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class LayoutTest {
    private static final Map<String, String> TAGS = Map.of("day", "18", "daytime", "true", "mctime", "12:10",
            "xpthislevel", "7", "xpcap", "10", "fps", "47", "light", "9", "biome", "Plains",
            "lighteye", "11", "slimes", "false");

    private static JsonObject translations;
    private static final Context SAMPLE = new Context() {
        public String tag(String name) {
            if (name.startsWith("potiondurationticks")) return "0";
            if (name.endsWith("damage") || name.endsWith("damageleft")) return "100";
            if (name.equals("raw")) return "$a\\{day}";
            if (name.equals("custom")) return "100% {day}%s";
            if (name.equals("forbidden")) throw new AssertionError("Evaluated unused branch");
            return TAGS.get(name);
        }

        public String translation(String name) {
            if (name.equals("layout.test")) return "{day} {custom} → %1$s %%";
            return translations.has(name) ? translations.get(name).getAsString() : name;
        }

        public String file(String name) {
            return "from " + name + " {day}";
        }

        public String icon(List<String> args) {
            return "image(" + String.join(",", args) + ")";
        }

        public String itemQuantity(String id, int damage) {
            return id + "=" + damage;
        }
    };

    private static int checks;

    private static void check(Object expected, Object actual) {
        checks++;
        if (!Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    private static Layout read(LayoutCodec codec, String source) throws IOException {
        return codec.read(new ByteArrayInputStream(source.getBytes(StandardCharsets.UTF_8)));
    }

    private static InputStream defaults() {
        return Objects.requireNonNull(LayoutTest.class.getResourceAsStream("/assets/ingameinfoxmlnirvana/ingameinfo.xml"));
    }

    private static List<String> evaluate(Layout layout) {
        List<String> result = new ArrayList<>();
        for (Alignment alignment : Alignment.values()) {
            for (List<Expression> line : layout.lines(alignment)) {
                StringBuilder output = new StringBuilder();
                for (Expression expression : line) output.append(expression.evaluate(SAMPLE));
                result.add(output.toString());
            }
        }
        return result;
    }

    private static void roundTrip(Layout layout) throws IOException {
        for (LayoutCodec codec : LayoutCodec.values()) {
            Layout reloaded = read(codec, codec.write(layout));
            check(evaluate(layout), evaluate(reloaded));
            for (Alignment alignment : Alignment.values()) {
                check(layout.lines(alignment).size(), reloaded.lines(alignment).size());
            }
        }
    }

    private static void expression(String source, String expected) throws IOException {
        Layout layout = read(LayoutCodec.TXT, source);
        check(List.of(expected), evaluate(layout));
        roundTrip(layout);
    }

    private static void invalid(LayoutCodec codec, String source) {
        try {
            read(codec, source);
            throw new AssertionError("Accepted an invalid layout");
        } catch (IOException expected) {
            check(true, !expected.getMessage().isBlank());
        }
    }

    private static void files(Layout layout) throws IOException {
        Path directory = Files.createTempDirectory("igi-layout-test");
        try {
            LayoutFiles files = new LayoutFiles(directory);
            check(evaluate(layout), evaluate(files.load(LayoutFiles.DEFAULT_NAME, LayoutTest::defaults)));
            for (String extension : List.of("xml", "json", "txt")) {
                String name = "InGameInfo." + extension;
                files.save(name, layout);
                check(evaluate(layout), evaluate(files.load(name, LayoutTest::defaults)));
            }
            check(3, files.names().size());
            Path other = directory.resolve("other.json");
            Files.writeString(other, "{}");
            try {
                files.save("other.json", layout);
                throw new AssertionError("Overwrote unrelated JSON");
            } catch (IOException expected) {
                check("{}", Files.readString(other));
            }
            try {
                files.firstLine("other.json");
                throw new AssertionError("Read a foreign configuration");
            } catch (IOException expected) {
                check(true, expected.getMessage().contains(".txt"));
            }
            Files.createDirectory(directory.resolve("ingameinfo"));
            Path data = directory.resolve("ingameinfo/value.dat");
            Files.writeString(data, "1234");
            check("1234", files.firstLine("ingameinfo/value.dat"));
            Files.delete(data);
            files.save("InGameInfo.xml", layout);
            check(evaluate(layout), evaluate(files.load("InGameInfo.xml", LayoutTest::defaults)));
            Files.writeString(directory.resolve("line.txt"), "\uFEFF第一行\nsecond");
            check("第一行", files.firstLine("line.txt"));
            try {
                files.firstLine("../outside.txt");
                throw new AssertionError("Accepted a parent directory");
            } catch (IOException expected) {
                check(true, expected.getMessage().contains("path"));
            }
        } finally {
            try (var children = Files.list(directory)) {
                for (Path path : children.toList()) Files.delete(path);
            }
            Files.delete(directory);
        }
    }

    public static void main(String[] args) throws IOException {
        com.gctn.ingameinfoxmlnirvana.client.TagCatalogTest.verify();
        try (var language = LayoutTest.class.getResourceAsStream("/assets/ingameinfoxmlnirvana/lang/en_us.json")) {
            translations = JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(language), StandardCharsets.UTF_8)).getAsJsonObject();
        }
        Layout layout;
        try (InputStream stream = defaults()) {
            layout = LayoutCodec.XML.read(stream);
        }
        check(6, layout.lines(Alignment.TOPLEFT).size());
        check(3, layout.lines(Alignment.BOTTOMLEFT).size());
        check(14, layout.lines(Alignment.BOTTOMRIGHT).size());
        List<String> lines = evaluate(layout);
        check("Day 18, 12:10 (§eDay time§f)", lines.get(0));
        check("§fEXP: §e7§f / §e10§f (§e70%§f)", lines.get(3));
        check("FPS: §e47", lines.get(4));
        roundTrip(layout);
        files(layout);
        try (InputStream original = LayoutTest.class.getResourceAsStream("/upstream.xml")) {
            Layout old = LayoutCodec.XML.read(Objects.requireNonNull(original));
            check(evaluate(old), lines);
            roundTrip(old);
        }
        expression("<mul[2147483647/2147483647]>", "4611686014132420609");
        expression("<if[<daytime>[yes/<forbidden>]]>", "yes");
        expression("<if[false[<forbidden>/]]>", "");
        expression("<max[4/3[high/low]]> <min[9/1]>", "high 1");
        expression("<operation[ge/5/6/5/<forbidden>/hit/miss]>", "hit");
        expression("<op[eq/石头/soil/石头/a/b/c]>", "b");
        expression("<op[ne/a/a/b/one/two]> <op[lt/1/2/ok]> <op[le/1/1/ok]>", "two ok ok");
        expression("<concat[<add[1/3]>/x/<sub[5/2]>/x/<mul[0.5/5]>]>", "4x3x2.5");
        expression("<round[<percentage[7/20]>/1]> <div[4/2]> <mod[5.5/2]> <modint[5/2]>", "35.0 2.0 1.5 1");
        expression("<and[true/<not[false]>]> <or[true/<forbidden>]> <xor[true/true]>", "true true false");
        expression("<more[9/8/7]> <less[1/2/3]> <equals[2/2.0]> <in[b/a/b/c]>", "true true true true");
        expression("<file[info.txt]> <itemquantity[minecraft:stone]> <img[a/2]>", "from info.txt 18 minecraft:stone=-1 image(a,2)");
        expression("<translate[%s %s/hi/there]> <formattednumber[000/3]>", "hi there 003");
        expression("<trans[layout.test/<raw>]>", "18 100% {day}%s → $a\\{day} %");
        expression("<str[]>", "");
        expression("<icon[minecraft:textures\\/item\\/apple.png/0/0/8/8]>", "image(minecraft:textures/item/apple.png,0,0,8,8)");
        expression("<icon[a/0/1/2/3/4/5]> <icon[b/1/2/3/4/5/6/7/8/9/10]>", "image(a,0,1,2,3,4,5) image(b,1,2,3,4,5,6,7,8,9,10)");
        expression("\\<x\\>\\/\\[a\\]\\\\中文 $e{DAY} {unknown} {raw}", "<x>/[a]\\中文 §e18 {unknown} $a\\{day}");
        Layout mixed = read(LayoutCodec.TXT, "<top_left>a\n<mid-center>b\n<bot right>c");
        check(1, mixed.lines(Alignment.TOPLEFT).size());
        check(1, mixed.lines(Alignment.MIDDLECENTER).size());
        check(1, mixed.lines(Alignment.BOTTOMRIGHT).size());
        roundTrip(mixed);
        check(List.of("18"), evaluate(read(LayoutCodec.XML, "<config><lines at='midleft'><line><value type='variable'>day</value></line></lines></config>")));
        check(List.of("biome 12"), evaluate(read(LayoutCodec.JSON, "{\"topright\":[[{\"string\":\"biome \"},{\"integer\":12}]]}")));
        invalid(LayoutCodec.XML, "<!DOCTYPE config [<!ENTITY e 'X'>]><config/>");
        invalid(LayoutCodec.XML, "<config><lines at='topleft'>");
        invalid(LayoutCodec.XML, "<config><lines at='invalid'><line><str>x</str></line></lines></config>");
        invalid(LayoutCodec.XML, "<config><lines at='topleft'><line>" + "<not>".repeat(65)
                + "<str>true</str>" + "</not>".repeat(65) + "</line></lines></config>");
        invalid(LayoutCodec.JSON, "{\"topleft\":[[{\"if\":[]}]]}");
        invalid(LayoutCodec.JSON, "{\"topleft\":[[{\"str\":null}]]}");
        invalid(LayoutCodec.JSON, "{\"topleft\":[[{\"str\":{}}]]}");
        invalid(LayoutCodec.TXT, "a".repeat(2 * 1024 * 1024 + 1));
        invalid(LayoutCodec.TXT, "<if[true[bad]>");
        invalid(LayoutCodec.TXT, "<not[".repeat(100) + "true" + "]>".repeat(100));
        check(188, Alignment.BOTTOMRIGHT.x(200, 10, Alignment.BOTTOMRIGHT.defaults));
        check(45, Alignment.MIDDLECENTER.y(100, 10, Alignment.MIDDLECENTER.defaults));
        check(45, Alignment.BOTTOMCENTER.y(100, 10, Alignment.BOTTOMCENTER.defaults));
        System.out.println("Layout checks passed: " + checks);
    }
}
