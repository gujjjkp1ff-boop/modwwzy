package com.example.beautymod;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class BeautyScreen extends Screen {
    private static final int BG = 0xF0241F31, ROW = 0xFF342D45, HOVER = 0xFF4A4063,
            ACCENT = 0xFF7DE2C3, TEXT = 0xFFF4F0FF, DIM = 0xFFA79FBD, DARK = 0xFF17131F;
    private static final String[] TABS = {"Мои паки", "Каталог", "Предметы"};

    private record Click(int x, int y, int w, int h, Runnable action) {}
    private final List<Click> clicks = new ArrayList<>();

    private int tab, scroll, maxScroll, left, top, w, h;
    private EditBox search;
    private String query = "", status = "";
    private List<Modrinth.Pack> catalog;
    private Item source;

    public BeautyScreen() { super(Component.literal("Красота")); }

    @Override
    protected void init() {
        w = Math.min(420, width - 16);
        h = Math.min(260, height - 16);
        left = (width - w) / 2;
        top = (height - h) / 2;
        search = new EditBox(font, left + 10, top + 34, tab == 0 ? w - 164 : w - 20, 16, Component.literal("Поиск"));
        search.setValue(query);
        search.setHint(Component.literal(tab == 1 ? "Поиск, затем Enter" : "Поиск"));
        search.setResponder(s -> { query = s; if (tab != 1) scroll = 0; });
        addRenderableWidget(search);
        minecraft.getResourcePackRepository().reload();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        super.renderBackground(g, mx, my, delta);
        g.fill(left, top, left + w, top + h, BG);
        g.fill(left, top, left + w, top + 2, ACCENT);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        clicks.clear();
        int tw = (w - 20) / 3;
        for (int i = 0; i < 3; i++) {
            int n = i;
            button(g, left + 10 + i * tw, top + 8, tw - 4, 20, TABS[i], i == tab, mx, my, () -> open(n));
        }
        if (tab == 0) {
            button(g, left + w - 148, top + 33, 66, 18, "Обновить", false, mx, my,
                    () -> minecraft.getResourcePackRepository().reload());
            button(g, left + w - 78, top + 33, 68, 18, "Папка", false, mx, my,
                    () -> Util.getPlatform().openFile(packDir().toFile()));
        }
        int y = top + 56, bottom = top + h - 20;
        g.enableScissor(left, y, left + w, bottom);
        Component tooltip = null;
        if (tab == 0) packs(g, y, bottom, mx, my);
        else if (tab == 1) catalog(g, y, bottom, mx, my);
        else tooltip = items(g, y, bottom, mx, my);
        g.disableScissor();

        String hint = !status.isEmpty() ? status
                : !Modrinth.starterStatus.isEmpty() ? Modrinth.starterStatus
                : tab == 0 ? "Свой пак: перетащи .zip в это окно" : "";
        if (tab == 2) hint = source == null ? "1. Выбери, что изменить. Правый клик: сброс всех"
                : "2. Как должен выглядеть: " + source.getDescription().getString();
        g.drawString(font, font.plainSubstrByWidth(hint, w - 20), left + 10, top + h - 13, DIM, false);
        if (tooltip != null) g.renderTooltip(font, tooltip, mx, my);
    }

    private void button(GuiGraphics g, int x, int y, int bw, int bh, String label, boolean on,
                        int mx, int my, Runnable action) {
        boolean hover = inside(x, y, bw, bh, mx, my);
        g.fill(x, y, x + bw, y + bh, on ? ACCENT : hover ? HOVER : ROW);
        g.drawString(font, label, x + (bw - font.width(label)) / 2, y + (bh - 8) / 2, on ? DARK : TEXT, false);
        clicks.add(new Click(x, y, bw, bh, action));
    }

    private void row(GuiGraphics g, int y, String title, String sub) {
        g.fill(left + 10, y, left + w - 10, y + 26, ROW);
        g.drawString(font, font.plainSubstrByWidth(title, w - 110), left + 16, y + 4, TEXT, false);
        g.drawString(font, font.plainSubstrByWidth(sub, w - 110), left + 16, y + 15, DIM, false);
    }

    private void packs(GuiGraphics g, int y, int bottom, int mx, int my) {
        var repo = minecraft.getResourcePackRepository();
        List<Pack> list = repo.getAvailablePacks().stream()
                .filter(p -> !p.isRequired() && matches(p.getTitle().getString())).toList();
        maxScroll = Math.max(0, list.size() * 29 - (bottom - y));
        int ry = y - scroll;
        for (Pack p : list) {
            boolean on = repo.getSelectedIds().contains(p.getId());
            row(g, ry, p.getTitle().getString(), p.getDescription().getString().replace('\n', ' '));
            if (visible(ry, y, bottom))
                button(g, left + w - 86, ry + 4, 70, 18, on ? "Включён" : "Включить", on, mx, my, () -> toggle(p.getId()));
            ry += 29;
        }
    }

    private void toggle(String id) {
        var repo = minecraft.getResourcePackRepository();
        List<String> ids = new ArrayList<>(repo.getSelectedIds());
        if (!ids.remove(id)) ids.add(id); // последний в списке = высший приоритет
        repo.setSelected(ids);
        minecraft.options.updateResourcePacks(repo);
    }

    private void catalog(GuiGraphics g, int y, int bottom, int mx, int my) {
        if (catalog == null) return;
        maxScroll = Math.max(0, catalog.size() * 29 - (bottom - y));
        int ry = y - scroll;
        for (Modrinth.Pack p : catalog) {
            row(g, ry, p.title(), p.author() + ", скачиваний: " + p.downloads());
            if (visible(ry, y, bottom))
                button(g, left + w - 86, ry + 4, 70, 18, "Скачать", false, mx, my, () -> download(p));
            ry += 29;
        }
    }

    private void find() {
        status = "Загружаю каталог...";
        scroll = 0;
        Modrinth.search(query).whenComplete((list, error) -> minecraft.execute(() -> {
            if (error != null) status = "Нет связи с Modrinth. Проверь интернет и нажми Enter";
            else {
                catalog = list;
                status = list.isEmpty() ? "Ничего не найдено" : "Паки с modrinth.com";
            }
        }));
    }

    private void download(Modrinth.Pack p) {
        status = "Скачиваю: " + p.title();
        Modrinth.download(p).whenComplete((name, error) -> minecraft.execute(() -> {
            if (error != null) status = "Не удалось скачать. Попробуй ещё раз";
            else {
                minecraft.getResourcePackRepository().reload();
                status = "Готово! Включи пак во вкладке «Мои паки»";
            }
        }));
    }

    private Component items(GuiGraphics g, int y, int bottom, int mx, int my) {
        List<Item> list = BuiltInRegistries.ITEM.stream().filter(i -> i != Items.AIR
                && matches(i.getDescription().getString() + " " + BuiltInRegistries.ITEM.getKey(i))).toList();
        int cols = (w - 20) / 22;
        maxScroll = Math.max(0, (list.size() + cols - 1) / cols * 22 - (bottom - y));
        Component tooltip = null;
        for (int i = 0; i < list.size(); i++) {
            Item item = list.get(i);
            int x = left + 10 + i % cols * 22, cy = y + i / cols * 22 - scroll;
            if (cy + 20 < y || cy > bottom) continue;
            boolean hover = inside(x, cy, 20, 20, mx, my) && my >= y && my < bottom;
            g.fill(x, cy, x + 20, cy + 20, item == source || ItemSwaps.has(item) ? ACCENT : hover ? HOVER : ROW);
            g.renderItem(new ItemStack(item), x + 2, cy + 2);
            if (hover) tooltip = item.getDescription();
            if (visible(cy, y, bottom)) clicks.add(new Click(x, cy, 20, 20, () -> pick(item)));
        }
        return tooltip;
    }

    private void pick(Item item) {
        if (source == null) source = item;
        else { ItemSwaps.set(source, item); source = null; }
        query = "";
        search.setValue("");
    }

    private void open(int n) {
        tab = n; scroll = 0; maxScroll = 0; query = ""; status = ""; source = null;
        rebuildWidgets();
        if (n == 1) find();
    }

    private boolean matches(String s) { return s.toLowerCase().contains(query.toLowerCase()); }
    private static boolean visible(int y, int top, int bottom) { return y + 20 > top && y + 4 < bottom; }
    private static boolean inside(int x, int y, int bw, int bh, double mx, double my) {
        return mx >= x && mx < x + bw && my >= y && my < y + bh;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (b == 1 && tab == 2) { ItemSwaps.clear(); source = null; return true; }
        boolean inList = my >= top + 56 && my < top + h - 20;
        for (Click c : clicks) {
            if (b == 0 && inside(c.x, c.y, c.w, c.h, mx, my) && (c.y < top + 40 || inList)) {
                c.action.run();
                return true;
            }
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (sy * 24)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) { onClose(); return true; }
        if (tab == 1 && key == GLFW.GLFW_KEY_ENTER) { find(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    private static Path packDir() {
        return FabricLoader.getInstance().getGameDir().resolve("resourcepacks");
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        int added = 0;
        for (Path p : paths) {
            if (!p.getFileName().toString().toLowerCase().endsWith(".zip")) continue;
            try {
                Files.createDirectories(packDir());
                Files.copy(p, packDir().resolve(p.getFileName().toString()));
                added++;
            } catch (Exception e) {
                System.err.println("[beautymod] не удалось скопировать пак: " + e);
            }
        }
        minecraft.getResourcePackRepository().reload();
        status = added > 0 ? "Добавлено паков: " + added : "Нужен новый .zip файл";
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
