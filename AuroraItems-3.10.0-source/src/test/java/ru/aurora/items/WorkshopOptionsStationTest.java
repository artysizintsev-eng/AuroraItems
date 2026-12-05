package ru.aurora.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class WorkshopOptionsStationTest {
    @Test
    void stationRecipesRoundTripThroughYaml() {
        YamlConfiguration source = new YamlConfiguration();
        source.set("stations.anvil.enabled", true);
        source.set("stations.anvil.inputs", java.util.List.of("DIAMOND", "id:old_relic"));
        source.set("stations.anvil.output", 2);
        source.set("stations.smithing.enabled", true);
        source.set("stations.smithing.inputs", java.util.List.of(
                "NETHERITE_UPGRADE_SMITHING_TEMPLATE", "id:old_relic", "NETHERITE_INGOT"));

        WorkshopOptions options = WorkshopOptions.read(source);
        options.validate();

        YamlConfiguration saved = new YamlConfiguration();
        options.write(saved, "");
        WorkshopOptions loaded = WorkshopOptions.read(saved);
        loaded.validate();

        assertTrue(loaded.stationRecipe(WorkshopOptions.Station.ANVIL).enabled);
        assertEquals(java.util.List.of("DIAMOND", "id:old_relic"),
                loaded.stationRecipe(WorkshopOptions.Station.ANVIL).inputs);
        assertEquals(2, loaded.stationRecipe(WorkshopOptions.Station.ANVIL).output);
        assertTrue(loaded.stationRecipe(WorkshopOptions.Station.SMITHING).enabled);
    }

    @Test
    void stationRecipeRequiresExactSlotCount() {
        YamlConfiguration source = new YamlConfiguration();
        source.set("stations.anvil.enabled", true);
        source.set("stations.anvil.inputs", java.util.List.of("DIAMOND"));

        assertThrows(IllegalArgumentException.class, () -> WorkshopOptions.read(source));
    }
}