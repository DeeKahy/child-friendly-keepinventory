package com.childfriendly.keepinventory.mixin;

import com.childfriendly.keepinventory.ChildFriendlyKeepInventory;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Replaces the vanilla keepInventory gamerule check in the two places that
 * decide what a dying player drops:
 * - dropEquipment: whether the inventory is dropped on the ground
 * - getBaseExperienceReward: how much XP is dropped as orbs
 *
 * The per-player setting (or the mod's configured default) is used instead of
 * the gamerule, so the gamerule value is irrelevant for players.
 */
@Mixin(Player.class)
public abstract class PlayerMixin {
	@WrapOperation(
			method = "dropEquipment(Lnet/minecraft/server/level/ServerLevel;)V",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private Object childfriendly$keepInventoryForItemDrops(GameRules gameRules, GameRule<?> rule, Operation<Object> original) {
		return this.childfriendly$overrideKeepInventory(gameRules, rule, original);
	}

	@WrapOperation(
			method = "getBaseExperienceReward(Lnet/minecraft/server/level/ServerLevel;)I",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private Object childfriendly$keepInventoryForXpDrops(GameRules gameRules, GameRule<?> rule, Operation<Object> original) {
		return this.childfriendly$overrideKeepInventory(gameRules, rule, original);
	}

	@Unique
	private Object childfriendly$overrideKeepInventory(GameRules gameRules, GameRule<?> rule, Operation<Object> original) {
		if (rule == GameRules.KEEP_INVENTORY) {
			Player self = (Player) (Object) this;
			return ChildFriendlyKeepInventory.getStore().isEnabledFor(self.getUUID());
		}
		return original.call(gameRules, rule);
	}
}
