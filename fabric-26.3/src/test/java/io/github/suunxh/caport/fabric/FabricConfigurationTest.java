package io.github.suunxh.caport.fabric;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import java.nio.file.*;
import static org.junit.Assert.*;

public class FabricConfigurationTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void defaultsPersistAcrossRestart() {
        Path file = temp.getRoot().toPath().resolve("caport.properties");
        FabricConfiguration first = new FabricConfiguration(file);
        assertEquals(2, first.cooldownTicks);
        assertEquals(128, first.targetRange, 0);
        first.commandTemplate = "/teleport {x} {y} {z}";
        first.save();
        FabricConfiguration loaded = new FabricConfiguration(file);
        assertEquals(first.commandTemplate, loaded.commandTemplate);
    }

    @Test public void invalidValuesAreCorrectedAndSaved() throws Exception {
        Path file = temp.getRoot().toPath().resolve("caport.properties");
        Files.writeString(file, "pressurePlateRange=1000\ncoordinatePrecision=2.5\ncommandTemplate=/tp {x} {z}\ntargetBlockRange=NaN\n");
        FabricConfiguration c = new FabricConfiguration(file);
        assertEquals(64, c.plateRange, 0);
        assertEquals(128, c.targetRange, 0);
        assertEquals(5, c.precision);
        assertEquals("/tp {x} {y} {z}", c.commandTemplate);
        FabricConfiguration restarted = new FabricConfiguration(file);
        assertEquals(64, restarted.plateRange, 0);
    }

    @Test public void legacyDefaultsMigrateOnlyOnce() throws Exception {
        Path file = temp.getRoot().toPath().resolve("legacy.properties");
        Files.writeString(file, "directCommandCooldownTicks=20\ntargetBlockRange=100\nmode=MANUAL_CONFIRMATION\n");
        FabricConfiguration upgraded = new FabricConfiguration(file);
        assertEquals(2, upgraded.cooldownTicks);
        assertEquals(128, upgraded.targetRange, 0);
        upgraded.cooldownTicks = 20;
        upgraded.targetRange = 80;
        upgraded.save();
        FabricConfiguration reloaded = new FabricConfiguration(file);
        assertEquals(20, reloaded.cooldownTicks);
        assertEquals(80, reloaded.targetRange, 0);
    }

    @Test public void customCooldownsSurviveUpgradeAndReload() throws Exception {
        for (int ticks : new int[] {0, 7, 40}) {
            Path file = temp.getRoot().toPath().resolve("custom-" + ticks + ".properties");
            Files.writeString(file, "directCommandCooldownTicks=" + ticks + "\n");
            assertEquals(ticks, new FabricConfiguration(file).cooldownTicks);
            assertEquals(ticks, new FabricConfiguration(file).cooldownTicks);
        }
    }

    @Test public void invalidCooldownUsesTheNewDefaultAndPersists() throws Exception {
        Path file = temp.getRoot().toPath().resolve("invalid.properties");
        Files.writeString(file, "directCommandCooldownTicks=-5\n");
        assertEquals(2, new FabricConfiguration(file).cooldownTicks);
        assertEquals(2, new FabricConfiguration(file).cooldownTicks);
    }

    @Test public void practiceHudAndSlotSettingsPersistAndValidate() {
        Path file = temp.getRoot().toPath().resolve("practice.properties");
        FabricConfiguration config = new FabricConfiguration(file);
        assertEquals(1, config.emeraldSlot);
        assertEquals(2, config.redDyeSlot);
        assertEquals(3, config.slimeballSlot);
        assertTrue(config.hudEnabled);
        assertTrue(config.localFlightEnabled);
        assertEquals(1.0, config.freecamSpeed, 1e-6);
        assertEquals(0x55FFFF, config.localHudColor);
        assertEquals(0xFFAA00, config.realHudColor);

        config.emeraldSlot = 3;
        config.redDyeSlot = 3;
        config.slimeballSlot = 3;
        config.hudX = 0.6;
        config.hudY = 0.8;
        config.localHudColor = 0x55FF55;
        config.realHudColor = 0xFF5555;
        config.localFlightEnabled = false;
        config.freecamSpeed = 2.5;
        config.save();

        FabricConfiguration loaded = new FabricConfiguration(file);
        assertEquals(3, loaded.emeraldSlot);
        assertEquals(4, loaded.redDyeSlot);
        assertEquals(5, loaded.slimeballSlot);
        assertEquals(0.6, loaded.hudX, 1e-6);
        assertEquals(0.8, loaded.hudY, 1e-6);
        assertEquals(0x55FF55, loaded.localHudColor);
        assertEquals(0xFF5555, loaded.realHudColor);
        assertFalse(loaded.localFlightEnabled);
        assertEquals(2.5, loaded.freecamSpeed, 1e-6);
    }
}
