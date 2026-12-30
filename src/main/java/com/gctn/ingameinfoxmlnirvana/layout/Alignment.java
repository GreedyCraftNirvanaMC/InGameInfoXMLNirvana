package com.gctn.ingameinfoxmlnirvana.layout;

import java.util.Locale;

public enum Alignment {
    TOPLEFT(2, 2), TOPCENTER(0, 2), TOPRIGHT(-2, 2),
    MIDDLELEFT(2, 0), MIDDLECENTER(0, 0), MIDDLERIGHT(-2, 0),
    BOTTOMLEFT(2, -2), BOTTOMCENTER(0, -45), BOTTOMRIGHT(-2, -2);

    public final Offset defaults;

    Alignment(int x, int y) {
        defaults = new Offset(x, y);
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    static String normalize(String name) {
        String key = name.toLowerCase(Locale.ROOT).replace("_", "").replace(" ", "").replace("-", "");
        if (key.startsWith("mid") && !key.startsWith("middle")) key = "middle" + key.substring(3);
        if (key.startsWith("bot") && !key.startsWith("bottom")) key = "bottom" + key.substring(3);
        return key;
    }

    public static Alignment parse(String name) {
        return valueOf(normalize(name).toUpperCase(Locale.ROOT));
    }

    public int x(int width, int lineWidth, Offset offset) {
        return offset.x + switch (this) {
            case TOPLEFT, MIDDLELEFT, BOTTOMLEFT -> 0;
            case TOPCENTER, MIDDLECENTER, BOTTOMCENTER -> (width - lineWidth) / 2;
            default -> width - lineWidth;
        };
    }

    public int y(int height, int blockHeight, Offset offset) {
        return offset.y + switch (this) {
            case TOPLEFT, TOPCENTER, TOPRIGHT -> 0;
            case MIDDLELEFT, MIDDLECENTER, MIDDLERIGHT -> (height - blockHeight) / 2;
            default -> height - blockHeight;
        };
    }

    public record Offset(int x, int y) {
        public static Offset parse(String value) {
            String[] pair = value.strip().split("\\s+");
            if (pair.length != 2) throw new IllegalArgumentException("Expected X Y");
            return new Offset(Integer.parseInt(pair[0]), Integer.parseInt(pair[1]));
        }

        @Override
        public String toString() {
            return x + " " + y;
        }
    }
}
