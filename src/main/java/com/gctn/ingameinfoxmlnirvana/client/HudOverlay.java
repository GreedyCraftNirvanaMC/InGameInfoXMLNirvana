package com.gctn.ingameinfoxmlnirvana.client;

import com.gctn.ingameinfoxmlnirvana.layout.Alignment;
import com.gctn.ingameinfoxmlnirvana.layout.Expression;
import com.gctn.ingameinfoxmlnirvana.layout.Layout;
import com.gctn.ingameinfoxmlnirvana.layout.LayoutFiles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.gctn.ingameinfoxmlnirvana.InGameInfoXMLNirvana.ID;
import static com.gctn.ingameinfoxmlnirvana.InGameInfoXMLNirvana.LOGGER;

final class HudOverlay {
    private static final Pattern ICON = Pattern.compile("\u0001([0-9]{1,8})\u0002");
    private static final ResourceLocation DEFAULT = ResourceLocation.fromNamespaceAndPath(ID, "ingameinfo.xml");
    private static final ResourceLocation LEGACY = ResourceLocation.fromNamespaceAndPath("ingameinfo", "ingameinfo.xml");

    final TagCatalog tags = new TagCatalog();
    final LayoutFiles files = new LayoutFiles(FMLPaths.CONFIGDIR.get());
    final ClientConfig config;
    boolean enabled = true;

    private final Set<String> reported = new HashSet<>();
    private final List<Row> rows = new ArrayList<>();
    private DisplayCache cache = new DisplayCache(files);
    private Layout layout;
    private String requested;
    private float scale = 1;

    HudOverlay(ClientConfig config) {
        this.config = config;
    }

    void unload() {
        cache = new DisplayCache(files);
        rows.clear();
    }

    void invalidate() {
        requested = null;
    }

    void load(String name) throws IOException {
        var resources = Minecraft.getInstance().getResourceManager();
        // 先完整解析，再替换当前布局。外部配置损坏时仍可继续使用上一份成功的布局。
        Layout next = files.load(name, () -> resources.open(resources.getResource(LEGACY).isPresent() ? LEGACY : DEFAULT));
        layout = next;
        requested = name;
        reported.clear();
        rows.clear();
        cache = new DisplayCache(files);
        LOGGER.info("Loaded HUD layout {}", name);
    }

    void save(String name) throws IOException {
        if (layout == null) load(config.filename.get());
        files.save(name, layout);
    }

    private void updateLayout() {
        String filename = config.filename.get();
        if (filename.equals(requested)) return;
        try {
            load(filename);
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("Cannot load HUD layout {}: {}", filename, e.getMessage());
            if (layout == null) {
                try {
                    load("default");
                } catch (IOException | IllegalArgumentException failure) {
                    LOGGER.error("Cannot load the bundled layout", failure);
                }
            }
            // 不要在每个客户端刻重新打开损坏的文件。/igi reload 可立即重试。
            requested = filename;
        }
    }

    boolean visible(Minecraft mc) {
        return enabled && config.spec.isLoaded() && mc.level != null && mc.player != null && mc.gameMode != null
                && !mc.options.hideGui && config.replaceDebug.get() == mc.getDebugOverlay().showDebugScreen()
                && (config.showOnPlayerList.get() || !mc.options.keyPlayerList.isDown())
                && (mc.screen == null || config.showInChat.get() && mc.screen instanceof ChatScreen);
    }

    void tick(Minecraft mc) {
        rows.clear();
        if (mc.level == null || mc.player == null || !config.spec.isLoaded()) return;
        updateLayout();
        if (layout == null || !visible(mc)) return;
        scale = config.scale.get().floatValue();
        int width = (int) (mc.getWindow().getGuiScaledWidth() / scale);
        int height = (int) (mc.getWindow().getGuiScaledHeight() / scale);
        int spacing = mc.font.lineHeight + 1;
        cache.update(config.fileInterval.get());
        Frame frame = new Frame(mc, tags, cache);
        for (Alignment anchor : Alignment.values()) {
            var lines = layout.lines(anchor);
            if (lines.isEmpty()) continue;
            List<Line> visible = new ArrayList<>();
            for (List<Expression> line : lines) {
                StringBuilder raw = new StringBuilder();
                for (Expression expression : line) {
                    try {
                        raw.append(expression.evaluate(frame));
                    } catch (RuntimeException e) {
                        String problem = expression.type().key() + ": " + e.getMessage();
                        if (reported.size() < 20 && reported.add(problem)) LOGGER.warn("HUD expression failed: {}", problem, e);
                        raw.append('?');
                    }
                }
                if (!raw.isEmpty()) visible.add(compose(raw.toString(), frame, mc.font));
            }
            Alignment.Offset offset = config.offset(anchor);
            int y = anchor.y(height, visible.size() * spacing, offset);
            for (Line line : visible) {
                rows.add(new Row(anchor.x(width, mc.font.width(line.text), offset), y, line));
                y += spacing;
            }
        }
    }

    private static Line compose(String raw, Frame frame, Font font) {
        Matcher matcher = ICON.matcher(raw);
        if (!matcher.find()) return new Line(raw, List.of());
        StringBuilder text = new StringBuilder();
        List<InlineIcon> icons = new ArrayList<>();
        int previous = 0;
        int space = Math.max(1, font.width(" "));
        do {
            text.append(raw, previous, matcher.start());
            int index = Integer.parseInt(matcher.group(1));
            if (index < frame.icons.size()) {
                HudIcon icon = frame.icons.get(index);
                icons.add(new InlineIcon(font.width(text.toString()), icon));
                text.append(" ".repeat(Math.ceilDiv(icon.width(), space)));
            }
            previous = matcher.end();
        } while (matcher.find());
        text.append(raw, previous, raw.length());
        return new Line(text.toString(), icons);
    }

    void draw(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (rows.isEmpty() || !visible(mc)) return;
        graphics.pose().pushPose();
        try {
            graphics.pose().scale(scale, scale, 1);
            boolean decorations = config.showOverlayItemIcons.get();
            for (Row row : rows) {
                graphics.drawString(mc.font, row.line.text, row.x, row.y, 0xFFFFFFFF, true);
                for (InlineIcon icon : row.line.icons) {
                    icon.icon.drawer().draw(graphics, row.x + icon.offset, row.y, decorations);
                }
            }
        } finally {
            graphics.pose().popPose();
        }
    }

    private record InlineIcon(int offset, HudIcon icon) {}
    private record Line(String text, List<InlineIcon> icons) {}
    private record Row(int x, int y, Line line) {}
}
