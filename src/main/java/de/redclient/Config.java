package de.redclient;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public class Config {
    public boolean noParticles = true;
    public int hitboxColor = 0, killColor = 0;
    public Map<String, Boolean> toggles = new HashMap<>();

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("redclient2.json");

    public boolean on(String id) { return toggles.getOrDefault(id, true); }
    public void flip(String id) { toggles.put(id, !on(id)); }

    static Config load() {
        try {
            Config c = new Gson().fromJson(Files.readString(FILE), Config.class);
            if (c != null) return c;
        } catch (Exception ignored) {}
        return new Config();
    }

    public void save() {
        try { Files.writeString(FILE, new Gson().toJson(this)); } catch (Exception ignored) {}
    }
}
