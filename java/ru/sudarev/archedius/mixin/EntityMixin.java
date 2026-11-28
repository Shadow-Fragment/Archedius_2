package ru.sudarev.archedius.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.Entity;
import ru.sudarev.archedius.HighlightClient;

/** Подсветка Знания: на клиенте заставляет игру рисовать контур вокруг выбранных существ. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "isCurrentlyGlowing", at = @At("RETURN"), cancellable = true, require = 0)
    private void archedius$glow(CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (!cir.getReturnValue() && self.level().isClientSide() && HighlightClient.shouldGlow(self)) {
            cir.setReturnValue(true);
        }
    }
}
