package ru.sudarev.archedius.client;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import ru.sudarev.archedius.Ab;
import ru.sudarev.archedius.ActionPayload;
import ru.sudarev.archedius.ClientBridge;
import ru.sudarev.archedius.KnowledgeScan;
import ru.sudarev.archedius.Shard;
import ru.sudarev.archedius.ShardData;

/**
 * Меню способностей (клавиша G): вкладка на каждый осколок и вкладка «Осколки».
 * Игра не ставится на паузу, так что в бою можно быстро переключить нужное.
 */
public class AbilityScreen extends Screen {
    private static final int ROW_H = 22;

    private interface Row {
        void build(int base, int y);
    }

    private int tab = 0;
    private int page = 0;
    private final List<Shard> owned = new ArrayList<>();

    public AbilityScreen() {
        super(Component.literal("Способности Архедиуса"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public void refresh() {
        rebuildWidgets();
    }

    // ---------- помощники ----------

    private void send(String action, String arg) {
        ClientPlayNetworking.send(new ActionPayload(action, arg));
    }

    private void label(int x, int y, int w, String text, String tip) {
        Button b = Button.builder(Component.literal(text), btn -> { }).bounds(x, y, w, 20).build();
        b.active = false;
        if (tip != null) b.setTooltip(Tooltip.create(Component.literal(tip)));
        addRenderableWidget(b);
    }

    private void button(int x, int y, int w, String text, String tip, Runnable action) {
        Button b = Button.builder(Component.literal(text), btn -> action.run()).bounds(x, y, w, 20).build();
        if (tip != null) b.setTooltip(Tooltip.create(Component.literal(tip)));
        addRenderableWidget(b);
    }

    private String onOff(ShardData d, String id) {
        return d.off().contains(id) ? "ВЫКЛ" : "ВКЛ";
    }

    // ---------- вкладки ----------

    private List<Row> shardRows(Shard s, ShardData d) {
        List<Row> rows = new ArrayList<>();
        String masterId = "shard:" + s.command;
        rows.add((x, y) -> {
            label(x, y, 200, "Осколок: " + s.title, "Общий переключатель: выключает все способности этого осколка.");
            button(x + 204, y, 160, onOff(d, masterId), null, () -> send("toggle", masterId));
        });

        for (Ab a : Ab.of(s)) {
            String kind = a.active() ? "Активная" : "Пассивная";
            rows.add((x, y) -> {
                label(x, y, 200, a.title() + (a.active() ? " [акт.]" : ""), kind + ": " + a.desc());
                if (a.paid() && !d.bought().contains(a.id())) {
                    button(x + 204, y, 160, "Купить: " + a.priceText(), "Нужно иметь предметы в инвентаре и уровни опыта.",
                            () -> send("buy", a.id()));
                } else {
                    button(x + 204, y, 160, onOff(d, a.id()), null, () -> send("toggle", a.id()));
                }
            });
        }

        if (s == Shard.LIGHT || s == Shard.SHADOW) {
            rows.add((x, y) -> {
                label(x, y, 200, "Дальность телепорта: " + d.tpRange() + " бл.", "Телепорт летит туда, куда вы смотрите, но не дальше этого значения.");
                button(x + 204, y, 78, "−", null, () -> send("range", String.valueOf(d.tpRange() - 1)));
                button(x + 286, y, 78, "+", null, () -> send("range", String.valueOf(d.tpRange() + 1)));
            });
        }

        if (s == Shard.KNOWLEDGE) {
            for (String key : d.unlocked()) {
                String id = "hl:" + key;
                rows.add((x, y) -> {
                    label(x, y, 200, "Подсветка: " + KnowledgeScan.title(key).getString(), "Открыта: накоплено " + KnowledgeScan.UNLOCK_AT + " убийств или добыч.");
                    button(x + 204, y, 160, onOff(d, id), null, () -> send("toggle", id));
                });
            }
            rows.add((x, y) -> label(x, y, 364, "Убейте или добудьте 10 раз что-то, чтобы открыть подсветку",
                    "Мобы и игроки светятся контуром. Руды показываются подсказкой над панелью предметов."));
        }

        if (s == Shard.ARCHEDIUS) {
            rows.add((x, y) -> button(x, y, 364, "Разъединить Архедиуса на пять осколков", "Осколки станут предметами в инвентаре.",
                    () -> send("separate", "")));
        }
        return rows;
    }

    private List<Row> shardsTabRows(ShardData d) {
        List<Row> rows = new ArrayList<>();
        for (Shard s : Shard.values()) {
            if (!d.has(s)) continue;
            rows.add((x, y) -> {
                label(x, y, 120, s.title, null);
                button(x + 124, y, 100, "Достать", "Достать осколок из себя предметом (его можно передать или бросить).",
                        () -> send("extract", s.command));
                button(x + 228, y, 136, "Крупица: " + Shard.FRAGMENT_COST + " " + s.resourceName,
                        "Создать крупицу осколка для оружия. Осколок остаётся с вами.",
                        () -> send("fragment", s.command));
            });
        }
        if (rows.isEmpty()) {
            rows.add((x, y) -> label(x, y, 364, "У вас пока нет осколков", null));
        }
        return rows;
    }

    // ---------- построение экрана ----------

    @Override
    protected void init() {
        ShardData d = ClientBridge.data;
        owned.clear();
        for (Shard s : Shard.values()) {
            if (d.has(s)) owned.add(s);
        }
        if (tab > owned.size()) tab = owned.size();

        int cx = this.width / 2;
        int base = cx - 182;

        int n = owned.size() + 1;
        int tw = 56;
        int x0 = cx - (n * (tw + 2)) / 2;
        for (int i = 0; i < n; i++) {
            final int idx = i;
            String text = i < owned.size() ? owned.get(i).title : "Осколки";
            Button b = Button.builder(Component.literal(text), btn -> {
                tab = idx;
                page = 0;
                rebuildWidgets();
            }).bounds(x0 + i * (tw + 2), 6, tw, 20).build();
            b.active = i != tab;
            addRenderableWidget(b);
        }

        List<Row> rows = tab < owned.size() ? shardRows(owned.get(tab), d) : shardsTabRows(d);
        int perPage = Math.max(3, (this.height - 80) / ROW_H);
        int pages = Math.max(1, (rows.size() + perPage - 1) / perPage);
        if (page >= pages) page = pages - 1;

        int y = 34;
        for (int i = page * perPage; i < Math.min(rows.size(), (page + 1) * perPage); i++) {
            rows.get(i).build(base, y);
            y += ROW_H;
        }

        int by = this.height - 28;
        Button prev = Button.builder(Component.literal("<"), btn -> {
            page = Math.max(0, page - 1);
            rebuildWidgets();
        }).bounds(cx - 70, by, 20, 20).build();
        prev.active = page > 0;
        addRenderableWidget(prev);
        label(cx - 46, by, 40, (page + 1) + "/" + pages, null);
        Button next = Button.builder(Component.literal(">"), btn -> {
            page = page + 1;
            rebuildWidgets();
        }).bounds(cx - 2, by, 20, 20).build();
        next.active = page < pages - 1;
        addRenderableWidget(next);
        button(cx + 26, by, 70, "Закрыть", null, this::onClose);
    }
}
