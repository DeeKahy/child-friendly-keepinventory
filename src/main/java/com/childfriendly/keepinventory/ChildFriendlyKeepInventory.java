package com.childfriendly.keepinventory;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ChildFriendlyKeepInventory implements ModInitializer {
	public static final String MOD_ID = "child_friendly_keepinventory";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static KeepInventoryStore store;

	public static KeepInventoryStore getStore() {
		return store;
	}

	@Override
	public void onInitialize() {
		store = new KeepInventoryStore(
				FabricLoader.getInstance().getConfigDir().resolve(MOD_ID).resolve("settings.json"));
		store.load();

		CommandRegistrationCallback.EVENT.register(
				(dispatcher, registryAccess, environment) -> KeepInventoryCommand.register(dispatcher));

		// Belt and braces: settings are already saved on every change, but flush on stop too.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> store.save());

		LOGGER.info("Child Friendly Keep Inventory initialized (per-player keepInventory, ops only)");
	}
}
