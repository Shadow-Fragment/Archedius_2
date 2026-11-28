package ru.sudarev.archedius.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.LivingEntity;
import ru.sudarev.archedius.FlightService;

/** Полёт Архедиуса: «виртуальные элитры», без предмета в слоте нагрудника. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "canGlide", at = @At("HEAD"), cancellable = true, require = 0)
    private void archedius$virtualElytra(CallbackInfoReturnable<Boolean> cir) {
        if (FlightService.virtualGlide((LivingEntity) (Object) this)) {
            cir.setReturnValue(true);
        }
    }
}
