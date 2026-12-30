package com.gctn.ingameinfoxmlnirvana.layout;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record Expression(Function type, String text, List<Expression> args) {
    private static final Pattern VARIABLE = Pattern.compile("\\{([a-zA-Z0-9_]+)}");
    private static final Pattern COLOR = Pattern.compile("\\$(?=[0-9a-fk-orA-FK-OR])");
    private static final Pattern INTEGER = Pattern.compile("-?\\d{1,10}");

    public Expression {
        args = List.copyOf(args);
        if (!type.accepts(args.size())) {
            throw new IllegalArgumentException("Invalid argument count for " + type.key() + ": " + args.size());
        }
    }

    public static Expression literal(Function type, String text) {
        return new Expression(type, text, List.of());
    }

    public static Expression call(Function type, List<Expression> args) {
        return new Expression(type, "", args);
    }

    public String evaluate(Context context) {
        // 分支必须惰性求值，未选中的分支不能读文件或占用图标位置。
        return switch (type) {
            case STR, NUM -> interpolate(text, context);
            case VAR -> variable(text, context);
            case CONCAT -> {
                StringBuilder result = new StringBuilder();
                for (Expression arg : args) result.append(arg.evaluate(context));
                yield result.toString();
            }
            case IF -> bool(0, context) ? arg(1, context) : args.size() == 3 ? arg(2, context) : "";
            case NOT -> String.valueOf(!bool(0, context));
            case AND, OR, XOR -> logic(context);
            case GREATER, LESSER, EQUAL, CONTAINS -> compare(context);
            case OP -> select(context);
            case MAX, MIN -> {
                String first = arg(0, context);
                String second = arg(1, context);
                double a = Double.parseDouble(first);
                double b = Double.parseDouble(second);
                boolean left = type == Function.MAX ? a >= b : a <= b;
                yield args.size() == 4 ? arg(left ? 2 : 3, context) : (left ? first : second);
            }
            case ADD, SUB, MUL, DIV, PCT, ROUND, MOD, MODI -> arithmetic(arg(0, context), arg(1, context));
            case ITEMQUANTITY -> context.itemQuantity(arg(0, context),
                    args.size() == 1 ? -1 : Integer.parseInt(arg(1, context)));
            case FILE -> interpolate(context.file(arg(0, context)), context);
            case ICON -> context.icon(args.stream().map(a -> a.evaluate(context)).toList());
            case TRANS -> {
                // 资源包的翻译模板可以同时含有 {day} 和 %s。先展开模板再插入参数，
                // 防止自定义物品名中的花括号被当作标签，或标签值中的百分号被当作格式符。
                String pattern = expandVariables(context.translation(arg(0, context)), context, true);
                Object[] params = new Object[args.size() - 1];
                for (int i = 1; i < args.size(); i++) params[i - 1] = arg(i, context);
                yield pattern.indexOf('%') == -1 ? pattern : String.format(pattern, params);
            }
            case FORMATTEDNUMBER -> new DecimalFormat(arg(0, context)).format(Double.parseDouble(arg(1, context)));
            case FORMATTEDTIME -> new SimpleDateFormat(arg(0, context)).format(new Date());
        };
    }

    private String arg(int i, Context context) {
        return args.get(i).evaluate(context);
    }

    private boolean bool(int i, Context context) {
        return Boolean.parseBoolean(arg(i, context));
    }

    private static String variable(String name, Context context) {
        String value = context.tag(name.toLowerCase(Locale.ROOT));
        return value == null ? "{" + name + "}" : value;
    }

    private static String interpolate(String raw, Context context) {
        String colored = raw.indexOf('$') < 0 ? raw : COLOR.matcher(raw).replaceAll("§");
        return expandVariables(colored, context, false);
    }

    private static String expandVariables(String template, Context context, boolean inFormat) {
        if (template.indexOf('{') < 0) return template;
        return VARIABLE.matcher(template).replaceAll(m -> {
            String value = variable(m.group(1), context);
            return Matcher.quoteReplacement(inFormat ? value.replace("%", "%%") : value);
        });
    }

    private String logic(Context context) {
        boolean parity = false;
        for (int i = 0; i < args.size(); i++) {
            boolean value = bool(i, context);
            if (type == Function.AND && !value) return "false";
            if (type == Function.OR && value) return "true";
            parity ^= value;
        }
        return Boolean.toString(type == Function.XOR ? parity : type == Function.AND);
    }

    private static boolean equal(String a, String b) {
        if (a.equals(b)) return true;
        try {
            return Double.parseDouble(a) == Double.parseDouble(b);
        } catch (NumberFormatException nonNumeric) {
            return false;
        }
    }

    private String compare(Context context) {
        String previous = arg(0, context);
        for (int i = 1; i < args.size(); i++) {
            String next = arg(i, context);
            if (type == Function.CONTAINS) {
                if (equal(previous, next)) return "true";
            } else if (type == Function.EQUAL) {
                if (!equal(previous, next)) return "false";
            } else {
                double a = Double.parseDouble(previous);
                double b = Double.parseDouble(next);
                if (!(type == Function.GREATER ? a > b : a < b)) return "false";
                previous = next;
            }
        }
        return Boolean.toString(type != Function.CONTAINS);
    }

    private String select(Context context) {
        // 旧 op 依次存储操作符、基准、所有阈值、所有返回值和可选的默认值。
        String operator = arg(0, context).toLowerCase(Locale.ROOT);
        String base = arg(1, context);
        int count = (args.size() - 2) / 2;
        for (int i = 2; i < count + 2; i++) {
            String target = arg(i, context);
            boolean match = switch (operator) {
                case "gt" -> Double.parseDouble(base) > Double.parseDouble(target);
                case "ge" -> Double.parseDouble(base) >= Double.parseDouble(target);
                case "lt" -> Double.parseDouble(base) < Double.parseDouble(target);
                case "le" -> Double.parseDouble(base) <= Double.parseDouble(target);
                case "eq" -> equal(base, target);
                case "ne" -> !equal(base, target);
                default -> throw new IllegalArgumentException("Unknown operator: " + operator);
            };
            if (match) return arg(count + i, context);
        }
        return args.size() % 2 == 0 ? "" : arg(args.size() - 1, context);
    }

    private String arithmetic(String left, String right) {
        if (type == Function.MODI) {
            int divisor = Integer.parseInt(right);
            return divisor == 0 ? "0" : Integer.toString(Integer.parseInt(left) % divisor);
        }
        if ((type == Function.ADD || type == Function.SUB || type == Function.MUL)
                && INTEGER.matcher(left).matches() && INTEGER.matcher(right).matches()) {
            var a = new java.math.BigInteger(left);
            var b = new java.math.BigInteger(right);
            return switch (type) {
                case ADD -> a.add(b).toString();
                case SUB -> a.subtract(b).toString();
                default -> a.multiply(b).toString();
            };
        }
        double a = Double.parseDouble(left);
        double b = Double.parseDouble(right);
        if (type == Function.ROUND) {
            int places = Math.clamp(Integer.parseInt(right), -18, 18);
            if (places > 0) return String.format(Locale.ROOT, "%." + places + "f", a);
            double unit = Math.pow(10, -places);
            return Long.toString((long) (Math.round(a / unit) * unit));
        }
        double result = switch (type) {
            case ADD -> a + b;
            case SUB -> a - b;
            case MUL -> a * b;
            case DIV -> a / b;
            case PCT -> a / b * 100;
            case MOD -> Math.round((a % b) * 1e7) / 1e7;
            default -> throw new IllegalStateException(type.name());
        };
        return Double.toString(result);
    }
}
