package ru.sudarev.archedius;

import java.util.ArrayList;
import java.util.List;

/**
 * Каталог способностей. Именно он рисуется в меню (клавиша G).
 * Платные способности (priceItem != null) нужно купить, бесплатные работают сразу.
 */
public record Ab(String id, Shard shard, String title, String desc, boolean active,
                 String priceItem, int priceCount, int priceLevels, String priceText) {

    public boolean paid() {
        return priceItem != null;
    }

    public static final List<Ab> ALL = new ArrayList<>();

    private static void free(String id, Shard s, String title, String desc, boolean active) {
        ALL.add(new Ab(id, s, title, desc, active, null, 0, 0, ""));
    }

    private static void paid(String id, Shard s, String title, String desc, boolean active,
                             String item, int count, int levels, String text) {
        ALL.add(new Ab(id, s, title, desc, active, item, count, levels, text));
    }

    static {
        free("light_vision", Shard.LIGHT, "Ночное зрение", "Постоянное ночное зрение.", false);
        free("light_day", Shard.LIGHT, "Дневная сила", "Днём: регенерация и скорость.", false);
        free("light_guard", Shard.LIGHT, "Солнечная кора", "При получении урона: сопротивление II на 10 с (перезарядка 60 с).", false);
        paid("light_teleport", Shard.LIGHT, "Телепорт (клавиша V)", "Прыжок туда, куда вы смотрите. Тратит голод.", true,
                "minecraft:gold_ingot", 16, 15, "16 золота, 15 ур.");

        free("shadow_vision", Shard.SHADOW, "Ночное зрение", "Постоянное ночное зрение.", false);
        free("shadow_night", Shard.SHADOW, "Сила тьмы", "Ночью: регенерация и скорость.", false);
        free("shadow_veil", Shard.SHADOW, "Теневой удар", "В бою с обменом ударами: слепота, слабость, иссушение (перезарядка 60 с).", false);
        paid("shadow_teleport", Shard.SHADOW, "Телепорт (клавиша V)", "Прыжок туда, куда вы смотрите. Тратит голод.", true,
                "minecraft:amethyst_shard", 16, 15, "16 аметистов, 15 ур.");

        free("color_vision", Shard.COLOR, "Ночное зрение", "Постоянное ночное зрение.", false);
        free("color_blocks", Shard.COLOR, "Краски мира", "Эффект зависит от цвета блока под ногами.", false);

        free("blood_rage", Shard.BLOOD, "Жажда крови", "Чем меньше здоровья, тем больше регенерации и силы.", false);
        paid("blood_revive", Shard.BLOOD, "Возрождение", "Как тотем, но максимум здоровья делится пополам.", false,
                "minecraft:redstone", 16, 20, "16 красной пыли, 20 ур.");
        free("blood_potions", Shard.BLOOD, "Целебная кровь", "Зелья исцеления возвращают потерянные сердца.", false);

        free("knowledge_recipes", Shard.KNOWLEDGE, "Все рецепты", "Открывает все рецепты в книге.", false);

        free("arch_fall", Shard.ARCHEDIUS, "Плавное падение", "После падения на 5 блоков.", false);
        paid("arch_flight", Shard.ARCHEDIUS, "Полёт (двойной прыжок)", "Взлёт на 10 блоков и планирование без элитр.", true,
                "minecraft:diamond", 4, 25, "4 алмаза, 25 ур.");
    }

    public static Ab byId(String id) {
        for (Ab a : ALL) {
            if (a.id.equals(id)) return a;
        }
        return null;
    }

    public static List<Ab> of(Shard s) {
        List<Ab> out = new ArrayList<>();
        for (Ab a : ALL) {
            if (a.shard == s) out.add(a);
        }
        return out;
    }
}
