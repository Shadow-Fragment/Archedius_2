package ru.sudarev.archedius;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Какие осколки сейчас существуют в мире (хранится в мире). Один осколок на весь мир. */
public record Claims(List<String> taken) {
    public static final Claims EMPTY = new Claims(List.of());

    public static final Codec<Claims> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().optionalFieldOf("taken", List.of()).forGetter(Claims::taken)
    ).apply(i, Claims::new));
}
