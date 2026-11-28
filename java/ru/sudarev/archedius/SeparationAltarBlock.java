package ru.sudarev.archedius;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Алтарь разделения: разбирает Архедиуса обратно на пять осколков. */
public class SeparationAltarBlock extends Block {
    public SeparationAltarBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.ARCHEDIUS)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        MinecraftServer server = ((ServerLevel) level).getServer();
        if (!Stamp.marked(stack) && !ShardRegistry.claim(server, Shard.ARCHEDIUS)) {
            stack.shrink(1);
            sp.sendSystemMessage(Component.literal("Архедиус уже существует в этом мире. Этот предмет рассыпался."));
            return InteractionResult.SUCCESS;
        }
        stack.shrink(1);
        ShardRegistry.freeArchediusFlagOnly(server);
        PowerManager.giveAllFiveShards(sp);
        sp.sendSystemMessage(Component.literal("Сущность Архедиуса разделилась на пять осколков."));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        ShardData d = ModData.get(sp);
        if (!d.hasArchedius()) {
            sp.sendSystemMessage(Component.literal("Алтарь разделения: поднесите Сущность Архедиуса или станьте Архедиусом и нажмите пустой рукой."));
            return InteractionResult.SUCCESS;
        }
        MinecraftServer server = ((ServerLevel) level).getServer();
        ModData.set(sp, d.withoutArchedius());
        ShardRegistry.freeArchediusFlagOnly(server);
        PowerManager.giveAllFiveShards(sp);
        sp.sendSystemMessage(Component.literal("Вы разделились: пять осколков теперь предметы."));
        return InteractionResult.SUCCESS;
    }
}
