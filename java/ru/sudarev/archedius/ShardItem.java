package ru.sudarev.archedius;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Осколок: ПКМ, чтобы впитать его силу. */
public class ShardItem extends Item {
    private final Shard shard;

    public ShardItem(Properties properties, Shard shard) {
        super(properties);
        this.shard = shard;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        MinecraftServer server = ((ServerLevel) level).getServer();
        ItemStack stack = player.getItemInHand(hand);

        if (!Stamp.marked(stack)) {
            if (!ShardRegistry.claim(server, shard)) {
                stack.shrink(1);
                sp.sendSystemMessage(Component.literal("Осколок «" + shard.title + "» уже существует в этом мире. Этот предмет рассыпался."));
                return InteractionResult.FAIL;
            }
            Stamp.mark(stack);
        }
        if (ModData.get(sp).has(shard)) {
            sp.sendSystemMessage(Component.literal("У вас уже есть сила осколка: " + shard.title + "."));
            return InteractionResult.FAIL;
        }
        PowerManager.grant(sp, shard);
        stack.shrink(1);
        sp.sendSystemMessage(Component.literal("Вы впитали осколок: " + shard.title + "."));
        return InteractionResult.SUCCESS;
    }
}
