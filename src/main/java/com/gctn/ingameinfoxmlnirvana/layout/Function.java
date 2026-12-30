package com.gctn.ingameinfoxmlnirvana.layout;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public enum Function {
    STR(0, "string"), NUM(0, "number", "int", "integer", "float", "double"), VAR(0, "variable"),
    OP(-2, "operation"), CONCAT(-2), MAX(2, "maximum"), MIN(2, "minimum"),
    ITEMQUANTITY(1), TRANS(-1, "translate"), FORMATTEDTIME(1, "rltimef"), FORMATTEDNUMBER(2),
    ICON(1, "img", "image"), FILE(1),
    IF(2), NOT(1), AND(-2), OR(-2), XOR(-2), GREATER(-2, "more"), LESSER(-2, "less"),
    EQUAL(-2, "equals"), CONTAINS(-2, "in"),
    ADD(2), SUB(2), MUL(2), DIV(2), ROUND(2), MOD(2, "modulo"),
    MODI(2, "modint", "moduloi", "moduloint"), PCT(2, "percent", "percentage");

    private static final Map<String, Function> BY_NAME = new HashMap<>();
    private final String[] aliases;
    private final int arity;

    static {
        for (Function function : values()) {
            BY_NAME.put(function.key(), function);
            for (String alias : function.aliases) BY_NAME.put(alias, function);
        }
    }

    Function(int arity, String... aliases) {
        this.arity = arity;
        this.aliases = aliases;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean simple() {
        return arity == 0;
    }

    public boolean accepts(int size) {
        // 负数表示最少参数个数。旧格式中 min/max 还可各带两个分支。
        return switch (this) {
            case IF -> size == 2 || size == 3;
            case MAX, MIN -> size == 2 || size == 4;
            case ITEMQUANTITY -> size == 1 || size == 2;
            case ICON -> size == 1 || size == 2 || size == 5 || size == 7 || size == 11;
            default -> arity < 0 ? size >= -arity : size == arity;
        };
    }

    public static Function find(String name) {
        Function function = BY_NAME.get(name.toLowerCase(Locale.ROOT));
        if (function == null) throw new IllegalArgumentException("Unknown function: " + name);
        return function;
    }
}
