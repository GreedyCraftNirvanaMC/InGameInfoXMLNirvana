package com.gctn.ingameinfoxmlnirvana.layout;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;

public final class LayoutFiles {
    public static final String DEFAULT_NAME = "InGameInfo.xml";
    private final Path directory;

    public LayoutFiles(Path directory) {
        this.directory = directory.toAbsolutePath().normalize();
    }

    private Path resolve(String name) throws IOException {
        // 同时核对规范路径和实际路径，禁止通过父目录、符号链接或 Windows 数据流跳出配置目录。
        if (name.isBlank() || name.indexOf(':') >= 0 || Path.of(name).isAbsolute()) {
            throw new IOException("Expected a relative path inside config");
        }
        Path path = directory.resolve(name).normalize();
        if (!path.startsWith(directory) || path.equals(directory)
                || !path.getParent().toRealPath().startsWith(directory.toRealPath())
                || Files.isSymbolicLink(path)) {
            throw new IOException("Invalid config path: " + name);
        }
        return path;
    }

    public List<String> names() throws IOException {
        try (var files = Files.list(directory)) {
            return files.filter(Files::isRegularFile).map(p -> p.getFileName().toString())
                    .filter(n -> n.toLowerCase(Locale.ROOT).matches("ingameinfo.*\\.(xml|json|txt)"))
                    .sorted().toList();
        }
    }

    public Layout load(String name, DefaultResource defaults) throws IOException {
        if (name.equalsIgnoreCase("default") || (name.equals(DEFAULT_NAME) && Files.notExists(resolve(name)))) {
            try (InputStream stream = defaults.open()) {
                return LayoutCodec.XML.read(stream);
            }
        }
        try (InputStream stream = Files.newInputStream(resolve(name))) {
            return LayoutCodec.forFile(name).read(stream);
        }
    }

    public void save(String name, Layout layout) throws IOException {
        Path path = resolve(name);
        LayoutCodec codec = LayoutCodec.forFile(name);
        // 同一目录下也有其他模组的配置，禁止用布局覆盖不属于本模组的结构化文件。
        if (Files.exists(path) && codec != LayoutCodec.TXT) {
            try (InputStream stream = Files.newInputStream(path)) {
                codec.read(stream);
            } catch (IOException e) {
                throw new IOException("Refusing to overwrite a file that is not a valid HUD layout: " + name, e);
            }
        }
        String data = codec.write(layout);
        try (InputStream check = new java.io.ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8))) {
            codec.read(check);
        }
        // 先写同目录临时文件，避免保存中断后破坏正在使用的配置。
        Path temp = Files.createTempFile(path.getParent(), ".igi-", ".tmp");
        try {
            Files.writeString(temp, data, StandardCharsets.UTF_8);
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public String firstLine(String name) throws IOException {
        Path path = resolve(name);
        // 资源包可以提供默认布局，不能允许它把其他模组的凭证等配置内容显示到屏幕上。
        if (!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".txt")
                && !path.startsWith(directory.resolve("ingameinfo"))) {
            throw new IOException("Use a .txt file or the config/ingameinfo/ directory for file tags");
        }
        if (!Files.isRegularFile(path)) return "";
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            StringBuilder value = new StringBuilder();
            while (value.length() < 4096) {
                int c = reader.read();
                if (c == -1 || c == '\n' || c == '\r') break;
                if (c != '\uFEFF' || !value.isEmpty()) value.append((char) c);
            }
            return value.toString();
        }
    }

    @FunctionalInterface
    public interface DefaultResource {
        InputStream open() throws IOException;
    }
}
