package ru.sudarev.archedius;

/** Состояние, которое клиент получает от сервера (лежит в общем коде, чтобы его видели миксины). */
public final class ClientBridge {
    private ClientBridge() {}

    public static volatile ShardData data = ShardData.EMPTY;
    public static volatile boolean glide = false;
    public static volatile int selfId = -1;
    public static volatile double px, py, pz;
}
