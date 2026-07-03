package com.childfriendly.keepinventory.mixin;

import com.childfriendly.keepinventory.ChildFriendlyKeepInventory;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Replaces the vanilla keepInventory gamerule check in restoreFrom, which
 * decides whether the respawned player gets the old player's inventory, XP
 * and score copied over.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
	@WrapOperation(
			method = "restoreFrom(Lnet/minecraft/server/level/ServerPlayer;Z)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private Object childfriendly$keepInventoryOnRespawn(GameRules gameRules, GameRule<?> rule, Operation<Object> original) {
		if (rule == GameRules.KEEP_INVENTORY) {
			ServerPlayer self = (ServerPlayer) (Object) this;
			return ChildFriendlyKeepInventory.getStore().isEnabledFor(self.getUUID());
		}
		return original.call(gameRules, rule);
	}
}
