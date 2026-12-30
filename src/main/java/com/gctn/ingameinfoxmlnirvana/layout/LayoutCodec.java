package com.gctn.ingameinfoxmlnirvana.layout;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public enum LayoutCodec {
    XML, JSON, TXT;

    private static final int MAX_BYTES = 2 * 1024 * 1024;

    public static LayoutCodec forFile(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 1) throw new IllegalArgumentException("Expected .xml, .json or .txt");
        return valueOf(filename.substring(dot + 1).toUpperCase(Locale.ROOT));
    }

    static void checkDepth(int depth) {
        if (depth > 64) throw new IllegalArgumentException("Layout nesting exceeds 64 levels");
    }

    public Layout read(InputStream stream) throws IOException {
        byte[] bytes = stream.readNBytes(MAX_BYTES + 1);
        if (bytes.length > MAX_BYTES) throw new IOException("Layout exceeds 2 MiB");
        String source = new String(bytes, StandardCharsets.UTF_8);
        if (source.startsWith("\uFEFF")) source = source.substring(1);
        try {
            Layout layout = switch (this) {
                case XML -> parseXml(source);
                case JSON -> parseJson(source);
                case TXT -> TextLayout.parse(source);
            };
            if (layout.isEmpty()) throw new IOException("No HUD lines found");
            return layout;
        } catch (IllegalArgumentException | IllegalStateException | JsonParseException | SAXException e) {
            throw new IOException("Invalid " + this + " layout: " + e.getMessage(), e);
        }
    }

    public String write(Layout layout) throws IOException {
        return switch (this) {
            case XML -> writeXml(layout);
            case JSON -> writeJson(layout);
            case TXT -> TextLayout.write(layout);
        };
    }

    private static DocumentBuilder xmlBuilder() throws IOException {
        try {
            // 配置也可能来自资源包。禁止文档声明和外部实体，避免访问本机文件或网络。
            var factory = DocumentBuilderFactory.newDefaultInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setAttribute("jdk.xml.maxElementDepth", "72");
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler());
            return builder;
        } catch (ParserConfigurationException e) {
            throw new IOException("Cannot configure XML parser", e);
        }
    }

    private static Layout parseXml(String source) throws IOException, SAXException {
        Document document = xmlBuilder().parse(new InputSource(new StringReader(source)));
        Layout layout = new Layout();
        Element config = document.getDocumentElement();
        for (Element group : children(config)) {
            if (!group.getTagName().equalsIgnoreCase("lines")) continue;
            Alignment anchor = Alignment.parse(group.getAttribute("at"));
            for (Element line : children(group)) {
                if (line.getTagName().equalsIgnoreCase("line")) layout.add(anchor, xmlValues(line, 0));
            }
        }
        return layout;
    }

    private static List<Element> children(Element element) {
        List<Element> result = new ArrayList<>();
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element child) result.add(child);
        }
        return result;
    }

    private static List<Expression> xmlValues(Element parent, int depth) {
        checkDepth(depth);
        List<Expression> values = new ArrayList<>();
        for (Element child : children(parent)) {
            String name = child.getTagName();
            Function type = Function.find(name.equalsIgnoreCase("value") ? child.getAttribute("type") : name);
            values.add(type.simple() ? Expression.literal(type, child.getTextContent())
                    : Expression.call(type, xmlValues(child, depth + 1)));
        }
        return values;
    }

    private static String writeXml(Layout layout) throws IOException {
        Document doc = xmlBuilder().newDocument();
        Element config = doc.createElement("config");
        doc.appendChild(config);
        for (Alignment anchor : Alignment.values()) {
            if (layout.lines(anchor).isEmpty()) continue;
            Element group = doc.createElement("lines");
            group.setAttribute("at", anchor.key());
            config.appendChild(group);
            for (List<Expression> line : layout.lines(anchor)) {
                Element node = doc.createElement("line");
                group.appendChild(node);
                appendXml(doc, node, line);
            }
        }
        try {
            StringWriter writer = new StringWriter();
            var transformer = TransformerFactory.newDefaultInstance().newTransformer();
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
            transformer.transform(new DOMSource(doc), new StreamResult(writer));
            return writer.toString();
        } catch (TransformerException e) {
            throw new IOException("Cannot serialize XML layout", e);
        }
    }

    private static void appendXml(Document doc, Element parent, List<Expression> values) {
        for (Expression value : values) {
            Element node = doc.createElement(value.type().key());
            if (value.type().simple()) node.setTextContent(value.text());
            else appendXml(doc, node, value.args());
            parent.appendChild(node);
        }
    }

    private static Layout parseJson(String source) {
        Layout layout = new Layout();
        for (var group : JsonParser.parseString(source).getAsJsonObject().entrySet()) {
            Alignment anchor = Alignment.parse(group.getKey());
            for (JsonElement line : group.getValue().getAsJsonArray()) {
                layout.add(anchor, jsonValues(line.getAsJsonArray(), 0));
            }
        }
        return layout;
    }

    private static List<Expression> jsonValues(JsonArray array, int depth) {
        checkDepth(depth);
        List<Expression> values = new ArrayList<>();
        for (JsonElement element : array) {
            for (var entry : element.getAsJsonObject().entrySet()) {
                Function type = Function.find(entry.getKey());
                JsonElement data = entry.getValue();
                if (type.simple()) {
                    if (!data.isJsonPrimitive()) throw new IllegalArgumentException("Expected literal for " + type);
                    values.add(Expression.literal(type, data.getAsString()));
                } else {
                    values.add(Expression.call(type, jsonValues(data.getAsJsonArray(), depth + 1)));
                }
            }
        }
        return values;
    }

    private static String writeJson(Layout layout) {
        JsonObject config = new JsonObject();
        for (Alignment anchor : Alignment.values()) {
            if (layout.lines(anchor).isEmpty()) continue;
            JsonArray lines = new JsonArray();
            for (List<Expression> line : layout.lines(anchor)) lines.add(jsonArray(line));
            config.add(anchor.key(), lines);
        }
        return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(config) + "\n";
    }

    private static JsonArray jsonArray(List<Expression> values) {
        JsonArray array = new JsonArray();
        for (Expression value : values) {
            JsonObject object = new JsonObject();
            String name = value.type().key();
            // 保留前导零与长整数的原始文本，旧版同样使用 getAsString 读取数值。
            if (value.type().simple()) object.addProperty(name, value.text());
            else object.add(name, jsonArray(value.args()));
            array.add(object);
        }
        return array;
    }
}
