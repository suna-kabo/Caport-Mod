package io.github.suunxh.housingteleporthelper;

import net.minecraftforge.common.config.Configuration;
import org.junit.Rule;
import org.junit.Before;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.io.File;
import java.lang.reflect.Method;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import static org.junit.Assert.*;

public class ModConfigurationTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Before public void initializeForgeTestHome() throws Exception {
        Method bootstrap = FMLInjectionData.class.getDeclaredMethod("build", File.class, LaunchClassLoader.class);
        bootstrap.setAccessible(true);
        bootstrap.invoke(null, temp.getRoot(), null);
    }

    @Test public void safeDefaultsPersistAcrossLoads() {
        File file = new File(temp.getRoot(), "helper.cfg");
        ModConfiguration first = new ModConfiguration(); first.load(file);
        assertTrue(file.isFile());
        assertEquals(2, first.cooldownTicks);
        assertEquals(64, first.plateRange, 0);
        assertEquals(128, first.targetRange, 0);
        assertFalse(first.onboardingShown);
        ModConfiguration second = new ModConfiguration(); second.load(file);
        assertEquals(first.commandTemplate, second.commandTemplate);
        assertFalse(second.corrected);
        assertEquals(2, second.cooldownTicks);
        assertEquals(128, second.targetRange, 0);
    }

    @Test public void invalidSettingsRestoreSafeDefaults() {
        File file = new File(temp.getRoot(), "helper.cfg");
        Configuration raw = new Configuration(file);
        raw.get("general", "pressurePlateRange", 64.0).set(1000.0);
        raw.get("general", "targetBlockRange", 128.0).set(Double.NaN);
        raw.get("general", "coordinatePrecision", 5.0).set(1.5);
        raw.get("general", "commandTemplate", "").set("/tp {x} {y}");
        raw.save();
        ModConfiguration config = new ModConfiguration(); config.load(file);
        assertTrue(config.corrected);
        assertEquals(64, config.plateRange, 0);
        assertEquals(128, config.targetRange, 0);
        assertEquals(5, config.precision);
        assertEquals("/tp {x} {y} {z}", config.commandTemplate);
        ModConfiguration second = new ModConfiguration(); second.load(file);
        assertFalse(second.corrected);
    }

    @Test public void onboardingNoticeSurvivesRestart() {
        File file = new File(temp.getRoot(), "caport.cfg");
        ModConfiguration config = new ModConfiguration(); config.load(file);
        assertFalse(config.onboardingShown);
        config.markOnboardingShown();
        ModConfiguration restarted = new ModConfiguration(); restarted.load(file);
        assertTrue(restarted.onboardingShown);
    }

    @Test public void legacyConfigMigratesDefaultRangeAndCooldownPreservingCustomValues() {
        File file = new File(temp.getRoot(), "legacy.cfg");
        Configuration old = new Configuration(file);
        old.get("general", "directCommandCooldownTicks", 20.0).set(20.0);
        old.get("general", "targetBlockRange", 100.0).set(100.0);
        old.get("execution", "mode", "").set("MANUAL_CONFIRMATION");
        old.save();
        ModConfiguration upgraded = new ModConfiguration(); upgraded.load(file);
        assertEquals(2, upgraded.cooldownTicks);
        assertEquals(128, upgraded.targetRange, 0);
        assertFalse(upgraded.corrected);
        Configuration edited = new Configuration(file); edited.load();
        edited.get("general", "directCommandCooldownTicks", 2.0).set(20.0);
        edited.get("general", "targetBlockRange", 128.0).set(80.0);
        edited.save();
        ModConfiguration reloaded = new ModConfiguration(); reloaded.load(file);
        assertEquals(20, reloaded.cooldownTicks);
        assertEquals(80, reloaded.targetRange, 0);
    }

    @Test public void customCooldownsSurviveUpgradeAndReload() {
        for (int ticks : new int[] {0, 7, 40}) {
            File file = new File(temp.getRoot(), "custom-" + ticks + ".cfg");
            Configuration old = new Configuration(file);
            old.get("general", "directCommandCooldownTicks", 20.0).set((double) ticks);
            old.save();
            ModConfiguration upgraded = new ModConfiguration(); upgraded.load(file);
            assertEquals(ticks, upgraded.cooldownTicks);
            ModConfiguration reloaded = new ModConfiguration(); reloaded.load(file);
            assertEquals(ticks, reloaded.cooldownTicks);
        }
    }

    @Test public void invalidCooldownUsesTheNewDefaultAndPersists() {
        File file = new File(temp.getRoot(), "invalid-cooldown.cfg");
        Configuration old = new Configuration(file);
        old.get("general", "directCommandCooldownTicks", 20.0).set(-5.0);
        old.save();
        ModConfiguration upgraded = new ModConfiguration(); upgraded.load(file);
        assertTrue(upgraded.corrected);
        assertEquals(2, upgraded.cooldownTicks);
        ModConfiguration reloaded = new ModConfiguration(); reloaded.load(file);
        assertFalse(reloaded.corrected);
        assertEquals(2, reloaded.cooldownTicks);
    }

    @Test public void practiceHudAndSlotSettingsPersistAndValidate() {
        File file = new File(temp.getRoot(), "practice.cfg");
        ModConfiguration config = new ModConfiguration(); config.load(file);
        assertEquals(1, config.emeraldSlot);
        assertEquals(2, config.redDyeSlot);
        assertTrue(config.hudEnabled);
        assertEquals(0.02, config.hudX, 1e-6);
        assertEquals(0.02, config.hudY, 1e-6);
        assertEquals(0x55FFFF, config.localHudColor);
        assertEquals(0xFFAA00, config.realHudColor);
        assertFalse(config.includeYawPitch);

        config.emeraldSlot = 4;
        config.redDyeSlot = 4; // collides with emeraldSlot -> resolved to 5 on save
        config.hudEnabled = false;
        config.hudX = 0.75;
        config.hudY = 0.4;
        config.localHudColor = 0x55FF55;
        config.realHudColor = 0xFF55FF;
        config.includeYawPitch = true;
        config.save();

        ModConfiguration loaded = new ModConfiguration(); loaded.load(file);
        assertEquals(4, loaded.emeraldSlot);
        assertEquals(5, loaded.redDyeSlot);
        assertFalse(loaded.hudEnabled);
        assertEquals(0.75, loaded.hudX, 1e-6);
        assertEquals(0.4, loaded.hudY, 1e-6);
        assertEquals(0x55FF55, loaded.localHudColor);
        assertEquals(0xFF55FF, loaded.realHudColor);
        assertTrue(loaded.includeYawPitch);
    }
}
