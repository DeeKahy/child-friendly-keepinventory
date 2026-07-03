package com.childfriendly.keepinventory;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.players.NameAndId;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * /ikeepinv set <player> <true|false>
 * /ikeepinv get <player>
 * /ikeepinv clear <player>
 * /ikeepinv default [<true|false>]
 * /ikeepinv list
 *
 * All subcommands require gamemaster (operator level 2) permission.
 */
public final class KeepInventoryCommand {
	private KeepInventoryCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("ikeepinv")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("set")
						.then(Commands.argument("player", GameProfileArgument.gameProfile())
								.then(Commands.argument("value", BoolArgumentType.bool())
										.executes(KeepInventoryCommand::set))))
				.then(Commands.literal("get")
						.then(Commands.argument("player", GameProfileArgument.gameProfile())
								.executes(KeepInventoryCommand::get)))
				.then(Commands.literal("clear")
						.then(Commands.argument("player", GameProfileArgument.gameProfile())
								.executes(KeepInventoryCommand::clear)))
				.then(Commands.literal("default")
						.executes(KeepInventoryCommand::showDefault)
						.then(Commands.argument("value", BoolArgumentType.bool())
								.executes(KeepInventoryCommand::setDefault)))
				.then(Commands.literal("list")
						.executes(KeepInventoryCommand::list)));
	}

	private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		Collection<NameAndId> profiles = resolveProfiles(context);
		boolean value = BoolArgumentType.getBool(context, "value");
		KeepInventoryStore store = ChildFriendlyKeepInventory.getStore();
		for (NameAndId profile : profiles) {
			store.setOverride(profile.id(), value);
			context.getSource().sendSuccess(
					() -> Component.literal("keepInventory for " + describe(profile) + " is now " + value),
					true);
		}
		return profiles.size();
	}

	private static int get(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		Collection<NameAndId> profiles = resolveProfiles(context);
		KeepInventoryStore store = ChildFriendlyKeepInventory.getStore();
		for (NameAndId profile : profiles) {
			Boolean override = store.getOverride(profile.id());
			String message = override != null
					? "keepInventory for " + describe(profile) + " is " + override + " (explicit override)"
					: "keepInventory for " + describe(profile) + " is " + store.getDefaultEnabled()
							+ " (no override, using default)";
			context.getSource().sendSuccess(() -> Component.literal(message), false);
		}
		return profiles.size();
	}

	private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		Collection<NameAndId> profiles = resolveProfiles(context);
		KeepInventoryStore store = ChildFriendlyKeepInventory.getStore();
		int cleared = 0;
		for (NameAndId profile : profiles) {
			if (store.clearOverride(profile.id())) {
				cleared++;
				context.getSource().sendSuccess(
						() -> Component.literal("Removed keepInventory override for " + describe(profile)
								+ "; they now use the default (" + store.getDefaultEnabled() + ")"),
						true);
			} else {
				context.getSource().sendFailure(
						Component.literal(describe(profile) + " has no keepInventory override"));
			}
		}
		return cleared;
	}

	private static int setDefault(CommandContext<CommandSourceStack> context) {
		boolean value = BoolArgumentType.getBool(context, "value");
		ChildFriendlyKeepInventory.getStore().setDefaultEnabled(value);
		context.getSource().sendSuccess(
				() -> Component.literal("Default keepInventory (for players without an override) is now " + value),
				true);
		return 1;
	}

	private static int showDefault(CommandContext<CommandSourceStack> context) {
		boolean value = ChildFriendlyKeepInventory.getStore().getDefaultEnabled();
		context.getSource().sendSuccess(
				() -> Component.literal("Default keepInventory (for players without an override) is " + value),
				false);
		return 1;
	}

	private static int list(CommandContext<CommandSourceStack> context) {
		KeepInventoryStore store = ChildFriendlyKeepInventory.getStore();
		Map<UUID, Boolean> overrides = store.getOverrides();
		CommandSourceStack source = context.getSource();
		source.sendSuccess(
				() -> Component.literal("Default: " + store.getDefaultEnabled()
						+ " — explicit overrides: " + overrides.size()),
				false);
		for (Map.Entry<UUID, Boolean> entry : overrides.entrySet()) {
			String name = resolveName(source, entry.getKey());
			source.sendSuccess(
					() -> Component.literal("  " + name + " = " + entry.getValue()),
					false);
		}
		return overrides.size();
	}

	/**
	 * Resolves the "player" argument. GameProfileArgument alone would treat a
	 * raw UUID as a player *name* (and hash it into a bogus offline UUID), so
	 * if the literal argument text parses as a UUID we target that UUID
	 * directly. This lets admins configure players who have never joined.
	 */
	private static Collection<NameAndId> resolveProfiles(CommandContext<CommandSourceStack> context)
			throws CommandSyntaxException {
		String raw = rawArgument(context, "player");
		if (raw != null && raw.indexOf('-') >= 0) {
			try {
				UUID uuid = UUID.fromString(raw);
				Optional<NameAndId> cached = context.getSource().getServer().services().nameToIdCache().get(uuid);
				return List.of(cached.orElseGet(() -> new NameAndId(uuid, "")));
			} catch (IllegalArgumentException ignored) {
				// not a UUID after all, fall through to normal resolution
			}
		}
		return GameProfileArgument.getGameProfiles(context, "player");
	}

	private static String rawArgument(CommandContext<CommandSourceStack> context, String name) {
		for (ParsedCommandNode<CommandSourceStack> node : context.getNodes()) {
			if (node.getNode() instanceof ArgumentCommandNode<?, ?> argument && argument.getName().equals(name)) {
				return node.getRange().get(context.getInput());
			}
		}
		return null;
	}

	private static String describe(NameAndId profile) {
		String name = profile.name();
		return (name == null || name.isEmpty()) ? profile.id().toString() : name;
	}

	private static String resolveName(CommandSourceStack source, UUID uuid) {
		var player = source.getServer().getPlayerList().getPlayer(uuid);
		if (player != null) {
			return player.getGameProfile().name() + " (" + uuid + ")";
		}
		Optional<NameAndId> cached = source.getServer().services().nameToIdCache().get(uuid);
		if (cached.isPresent()) {
			return cached.get().name() + " (" + uuid + ")";
		}
		return uuid.toString();
	}
}
