package com.gctn.ingameinfoxmlnirvana.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import static com.gctn.ingameinfoxmlnirvana.InGameInfoXMLNirvana.ID;

final class TagScreen extends Screen {
    private final Map<String, List<TagRow>> categories = new TreeMap<>();
    private EditBox search;
    private TagList list;
    private String query = "";
    private int count;

    TagScreen(TagCatalog tags) {
        super(Component.translatable("gui." + ID + ".taglist"));
        String prefix = ID + ".tag.";
        for (TagCatalog.Entry entry : tags.entries()) {
            String category = I18n.get(prefix + "category." + entry.category() + ".name");
            String description = I18n.get(prefix + entry.name() + ".desc");
            categories.computeIfAbsent(category, key -> new ArrayList<>())
                    .add(new TagRow(entry.displayName(), description, String.join(", ", entry.aliases())));
        }
        categories.values().forEach(rows -> rows.sort(Comparator.comparing(row -> row.name)));
    }

    @Override
    protected void init() {
        int barWidth = Math.min(width - 24, 380);
        int left = (width - barWidth) / 2;
        list = addRenderableWidget(new TagList(minecraft, width, height - 65));
        Component hint = Component.translatable("gui." + ID + ".search");
        search = addRenderableWidget(new EditBox(font, left, height - 26, barWidth - 108, 20, hint));
        search.setHint(hint);
        search.setMaxLength(100);
        search.setValue(query);
        search.setResponder(this::filter);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(left + barWidth - 100, height - 26, 100, 20).build());
        filter(query);
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    private void filter(String text) {
        query = text;
        String pattern = text.strip().toLowerCase(Locale.ROOT);
        List<TagRow> visible = new ArrayList<>();
        count = 0;
        categories.forEach((category, rows) -> {
            boolean all = category.toLowerCase(Locale.ROOT).contains(pattern);
            boolean first = true;
            for (TagRow row : rows) {
                if (!all && !row.searchable.contains(pattern)) continue;
                if (first) visible.add(new TagRow(category, null, ""));
                first = false;
                visible.add(row);
                count++;
            }
        });
        list.show(visible);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title.copy().append("  §7(" + count + ")"), width / 2, 10, 0xFFFFFF);
        if (count == 0) {
            graphics.drawCenteredString(font, Component.translatable("gui." + ID + ".empty"), width / 2, height / 2, 0xBBBBBB);
        }
    }

    private static final class TagList extends ObjectSelectionList<TagRow> {
        TagList(Minecraft mc, int width, int height) {
            super(mc, width, height, 28, 32);
        }

        @Override
        public int getRowWidth() {
            return Math.min(getWidth() - 34, 540);
        }

        @Override
        protected int getScrollbarPosition() {
            return getRowRight() + 6;
        }

        void show(List<TagRow> rows) {
            replaceEntries(rows);
            setScrollAmount(0);
        }
    }

    private static final class TagRow extends ObjectSelectionList.Entry<TagRow> {
        private final String name;
        private final String description;
        private final String aliases;
        private final String searchable;

        TagRow(String name, String description, String aliases) {
            this.name = name;
            this.description = description;
            this.aliases = aliases;
            searchable = (name + " " + description + " " + aliases).toLowerCase(Locale.ROOT);
        }

        @Override
        public Component getNarration() {
            return Component.literal(description == null ? name : name + ". " + description);
        }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovering, float partialTick) {
            var mc = Minecraft.getInstance();
            var font = mc.font;
            if (description == null) {
                graphics.drawCenteredString(font, name, left + width / 2, top + 10, 0xFFDD75);
                return;
            }
            if (hovering) graphics.fill(left - 3, top, left + width, top + height, 0x303D8794);
            int column = Math.min(170, width / 2);
            graphics.drawString(font, name, left, top + (aliases.isEmpty() ? 10 : 4), 0x85E4E1);
            if (!aliases.isEmpty()) {
                graphics.drawString(font, font.plainSubstrByWidth(aliases, column - 6), left, top + 16, 0xA2A9B5);
            }
            List<FormattedCharSequence> lines = font.split(Component.literal(description), width - column - 3);
            int visible = Math.min(lines.size(), 3);
            int y = top + (height - visible * 9) / 2;
            for (int i = 0; i < visible; i++) {
                graphics.drawString(font, lines.get(i), left + column, y + i * 9, 0xEFEFEF);
            }
            if (hovering && mc.screen != null && (lines.size() > visible || font.width(aliases) >= column - 6)) {
                mc.screen.setTooltipForNextRenderPass(Component.literal(description + (aliases.isEmpty() ? "" : "\n" + aliases)));
            }
        }
    }
}
