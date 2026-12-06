package karashokleo.spell_wheel;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SpellWheelConfig
{
    private static final Logger LOGGER = LoggerFactory.getLogger("spell_wheel");
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("spell_wheel.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static SpellWheelConfig instance = new SpellWheelConfig();

    public boolean enabled = true;
    public boolean wheelTransition = true;
    public boolean showDetailsPanel = true;

    public static void load()
    {
        if (Files.exists(CONFIG_PATH))
        {
            try (var reader = Files.newBufferedReader(CONFIG_PATH))
            {
                var loaded = GSON.fromJson(reader, SpellWheelConfig.class);
                if (loaded != null)
                {
                    instance = loaded;
                    return;
                }
            } catch (Exception e)
            {
                LOGGER.warn("Failed to read SpellWheel config, using defaults", e);
            }
        }
        save();
    }

    public static void save()
    {
        try
        {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (var writer = Files.newBufferedWriter(CONFIG_PATH))
            {
                GSON.toJson(instance, writer);
            }
        } catch (IOException e)
        {
            LOGGER.warn("Failed to save SpellWheel config", e);
        }
    }

    public static boolean enabled()
    {
        return instance.enabled;
    }

    public static void setEnabled(boolean value)
    {
        instance.enabled = value;
        save();
    }

    public static boolean wheelTransition()
    {
        return instance.wheelTransition;
    }

    public static void setWheelTransition(boolean value)
    {
        instance.wheelTransition = value;
        save();
    }

    public static boolean showDetailsPanel()
    {
        return instance.showDetailsPanel;
    }

    public static void setShowDetailsPanel(boolean value)
    {
        instance.showDetailsPanel = value;
        save();
    }
}
