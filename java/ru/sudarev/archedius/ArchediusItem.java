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

/** Сущность Архедиуса: даёт все пять сил разом и бонусы Архедиуса. */
public class ArchediusItem extends Item {
    public ArchediusItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        MinecraftServer server = ((ServerLevel) level).getServer();
        ItemStack stack = player.getItemInHand(hand);

        if (!Stamp.marked(stack)) {
            if (!ShardRegistry.claim(server, Shard.ARCHEDIUS)) {
                stack.shrink(1);
                sp.sendSystemMessage(Component.literal("Архедиус уже существует в этом мире. Этот предмет рассыпался."));
                return InteractionResult.FAIL;
            }
            Stamp.mark(stack);
        }
        if (ModData.get(sp).hasArchedius()) {
            sp.sendSystemMessage(Component.literal("Сила Архедиуса уже с вами."));
            return InteractionResult.FAIL;
        }
        PowerManager.grantArchedius(sp);
        stack.shrink(1);
        sp.sendSystemMessage(Component.literal("Вы стали Архедиусом: все пять осколков едины."));
        return InteractionResult.SUCCESS;
    }
}
