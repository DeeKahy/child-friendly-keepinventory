package com.childfriendly.keepinventory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Holds the per-player keepInventory overrides and the fallback default,
 * persisted as JSON in the config directory. All access happens on the
 * server thread, so no synchronization is needed.
 */
public final class KeepInventoryStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private final Path file;
	private final Map<UUID, Boolean> overrides = new LinkedHashMap<>();
	private boolean defaultEnabled = false;

	public KeepInventoryStore(Path file) {
		this.file = file;
	}

	/** The effective setting used when a player dies. */
	public boolean isEnabledFor(UUID player) {
		return overrides.getOrDefault(player, defaultEnabled);
	}

	public Boolean getOverride(UUID player) {
		return overrides.get(player);
	}

	public void setOverride(UUID player, boolean enabled) {
		overrides.put(player, enabled);
		save();
	}

	/** @return true if there was an override to remove */
	public boolean clearOverride(UUID player) {
		boolean removed = overrides.remove(player) != null;
		if (removed) {
			save();
		}
		return removed;
	}

	public boolean getDefaultEnabled() {
		return defaultEnabled;
	}

	public void setDefaultEnabled(boolean enabled) {
		this.defaultEnabled = enabled;
		save();
	}

	public Map<UUID, Boolean> getOverrides() {
		return Map.copyOf(overrides);
	}

	public void load() {
		overrides.clear();
		defaultEnabled = false;
		if (!Files.exists(file)) {
			return;
		}
		try {
			JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			if (root.has("default")) {
				defaultEnabled = root.get("default").getAsBoolean();
			}
			if (root.has("players")) {
				for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("players").entrySet()) {
					try {
						overrides.put(UUID.fromString(entry.getKey()), entry.getValue().getAsBoolean());
					} catch (IllegalArgumentException e) {
						ChildFriendlyKeepInventory.LOGGER.warn("Skipping invalid UUID '{}' in {}", entry.getKey(), file);
					}
				}
			}
			ChildFriendlyKeepInventory.LOGGER.info("Loaded {} keepInventory override(s), default={}", overrides.size(), defaultEnabled);
		} catch (IOException | RuntimeException e) {
			ChildFriendlyKeepInventory.LOGGER.error("Failed to read {}, starting with empty settings", file, e);
		}
	}

	public void save() {
		JsonObject root = new JsonObject();
		root.addProperty("default", defaultEnabled);
		JsonObject players = new JsonObject();
		for (Map.Entry<UUID, Boolean> entry : overrides.entrySet()) {
			players.addProperty(entry.getKey().toString(), entry.getValue());
		}
		root.add("players", players);
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(root));
		} catch (IOException e) {
			ChildFriendlyKeepInventory.LOGGER.error("Failed to save {}", file, e);
		}
	}
}
