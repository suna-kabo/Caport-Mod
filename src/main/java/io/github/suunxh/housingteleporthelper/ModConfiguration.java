package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.CommandDelivery;
import io.github.suunxh.housingteleporthelper.core.PracticeHudConfig;
import io.github.suunxh.housingteleporthelper.core.TeleportCommandFormatter;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import java.io.File;

public final class ModConfiguration {
    public double targetRange, plateRange, coneHalfAngle, hudX, hudY;
    public int precision, cooldownTicks, emeraldSlot, redDyeSlot, localHudColor, realHudColor;
    public String commandTemplate;
    public boolean integerOnly, feedback, onboardingShown, hudEnabled, includeYawPitch, corrected;
    private Configuration savedConfig;

    public void load(File file) {
        Configuration config = new Configuration(file);
        savedConfig = config;
        config.load();
        targetRange = bounded(config, "targetBlockRange", 128, 1, 256, "Dedicated targeting ray length; does not change interaction reach.");
        Property rangeVersion = config.get("general", "targetRangeDefaultsVersion", 0, "Internal target-range default migration version.");
        if (rangeVersion.getInt() < 1) {
            if (targetRange == 100.0) {
                targetRange = 128.0;
                config.get("general", "targetBlockRange", targetRange).set(targetRange);
            }
            rangeVersion.set(1);
        }
        plateRange = bounded(config, "pressurePlateRange", 64, 1, 64, "Maximum three-dimensional search distance (hard cap 64).");
        coneHalfAngle = bounded(config, "pressurePlateConeHalfAngle", 30, 1, 89, "Horizontal cone half-angle in degrees; never includes blocks behind you.");
        precision = (int) bounded(config, "coordinatePrecision", 5, 0, 8, "Decimal places, 0 through 8. Rounded destinations are revalidated.");
        cooldownTicks = (int) bounded(config, "directCommandCooldownTicks", CommandDelivery.DEFAULT_COOLDOWN_TICKS, 0, 1200,
                "Shared block/plate direct-command cooldown; 2 ticks = about 0.1 seconds.");
        Property cooldownVersion = config.get("general", "cooldownDefaultsVersion", 0, "Internal cooldown-default migration version.");
        if (cooldownVersion.getInt() < 2) {
            if ((cooldownVersion.getInt() == 0 && cooldownTicks == 20) || cooldownTicks == 4) {
                cooldownTicks = CommandDelivery.DEFAULT_COOLDOWN_TICKS;
                config.get("general", "directCommandCooldownTicks", (double) cooldownTicks).set((double) cooldownTicks);
            }
            cooldownVersion.set(2);
        }
        integerOnly = config.get("general", "integerCoordinates", false, "Floor coordinates to integers; fractional surfaces may be rejected as unsafe.").getBoolean();
        feedback = config.get("general", "feedbackMessages", true, "Show concise action feedback.").getBoolean();
        onboardingShown = config.get("general", "onboardingShown", false,
                "Tracks whether the first-time /caport onboarding message has been shown.").getBoolean();
        Property template = config.get("general", "commandTemplate", TeleportCommandFormatter.DEFAULT_TEMPLATE,
                "One chat command with exactly one each of {x}, {y}, {z}. No newline or other placeholders.");
        commandTemplate = template.getString();
        if (!TeleportCommandFormatter.validTemplate(commandTemplate)) {
            commandTemplate = TeleportCommandFormatter.DEFAULT_TEMPLATE; template.set(commandTemplate); corrected = true;
        }

        emeraldSlot = (int) bounded(config, "practice", "emeraldSlot", PracticeHudConfig.DEFAULT_EMERALD_SLOT, 1, 9,
                "Default virtual hotbar slot (1-9) for Emerald checkpoint save.");
        int rawRedSlot = (int) bounded(config, "practice", "redDyeSlot", PracticeHudConfig.DEFAULT_RED_DYE_SLOT, 1, 9,
                "Default virtual hotbar slot (1-9) for Red Dye checkpoint return.");
        redDyeSlot = PracticeHudConfig.resolveDistinctSlot(rawRedSlot, emeraldSlot);
        if (redDyeSlot != rawRedSlot) {
            config.get("practice", "redDyeSlot", redDyeSlot).set(redDyeSlot);
            corrected = true;
        }
        hudEnabled = config.get("practice", "hudEnabled", true, "Show practice mode HUD overlay.").getBoolean();
        hudX = bounded(config, "practice", "hudX", PracticeHudConfig.DEFAULT_HUD_X, 0.0, 1.0,
                "Normalized horizontal HUD position (0.0 - 1.0).");
        hudY = bounded(config, "practice", "hudY", PracticeHudConfig.DEFAULT_HUD_Y, 0.0, 1.0,
                "Normalized vertical HUD position (0.0 - 1.0).");
        Property localColorProp = config.get("practice", "localHudColor", PracticeHudConfig.DEFAULT_LOCAL_COLOR,
                "Bright RGB color for Local Practice HUD.");
        localHudColor = PracticeHudConfig.sanitizeColor(localColorProp.getInt(PracticeHudConfig.DEFAULT_LOCAL_COLOR),
                PracticeHudConfig.DEFAULT_LOCAL_COLOR);
        if (localHudColor != localColorProp.getInt(PracticeHudConfig.DEFAULT_LOCAL_COLOR)) {
            localColorProp.set(localHudColor);
            corrected = true;
        }
        Property realColorProp = config.get("practice", "realHudColor", PracticeHudConfig.DEFAULT_REAL_COLOR,
                "Bright RGB color for Real Practice HUD.");
        realHudColor = PracticeHudConfig.sanitizeColor(realColorProp.getInt(PracticeHudConfig.DEFAULT_REAL_COLOR),
                PracticeHudConfig.DEFAULT_REAL_COLOR);
        if (realHudColor != realColorProp.getInt(PracticeHudConfig.DEFAULT_REAL_COLOR)) {
            realColorProp.set(realHudColor);
            corrected = true;
        }
        includeYawPitch = config.get("practice", "includeYawPitch", false,
                "Include yaw and pitch in /tp checkpoint return when supported.").getBoolean();

        if (config.hasChanged()) config.save();
    }

    public void markOnboardingShown() {
        if (savedConfig == null) throw new IllegalStateException("Configuration has not loaded");
        if (onboardingShown) return;
        onboardingShown = true;
        savedConfig.get("general", "onboardingShown", false).set(true);
        savedConfig.save();
    }

    public void save() {
        if (savedConfig == null) throw new IllegalStateException("Configuration has not loaded");
        targetRange = Math.max(1.0, Math.min(256.0, targetRange));
        cooldownTicks = Math.max(0, Math.min(1200, cooldownTicks));
        emeraldSlot = PracticeHudConfig.clampSlot(emeraldSlot, PracticeHudConfig.DEFAULT_EMERALD_SLOT);
        redDyeSlot = PracticeHudConfig.resolveDistinctSlot(redDyeSlot, emeraldSlot);
        hudX = PracticeHudConfig.clampNormalized(hudX, PracticeHudConfig.DEFAULT_HUD_X);
        hudY = PracticeHudConfig.clampNormalized(hudY, PracticeHudConfig.DEFAULT_HUD_Y);
        localHudColor = PracticeHudConfig.sanitizeColor(localHudColor, PracticeHudConfig.DEFAULT_LOCAL_COLOR);
        realHudColor = PracticeHudConfig.sanitizeColor(realHudColor, PracticeHudConfig.DEFAULT_REAL_COLOR);

        savedConfig.get("general", "targetBlockRange", 128.0).set(targetRange);
        savedConfig.get("general", "directCommandCooldownTicks", (double) cooldownTicks).set((double) cooldownTicks);
        savedConfig.get("general", "onboardingShown", false).set(onboardingShown);
        savedConfig.get("practice", "emeraldSlot", PracticeHudConfig.DEFAULT_EMERALD_SLOT).set(emeraldSlot);
        savedConfig.get("practice", "redDyeSlot", PracticeHudConfig.DEFAULT_RED_DYE_SLOT).set(redDyeSlot);
        savedConfig.get("practice", "hudEnabled", true).set(hudEnabled);
        savedConfig.get("practice", "hudX", PracticeHudConfig.DEFAULT_HUD_X).set(hudX);
        savedConfig.get("practice", "hudY", PracticeHudConfig.DEFAULT_HUD_Y).set(hudY);
        savedConfig.get("practice", "localHudColor", PracticeHudConfig.DEFAULT_LOCAL_COLOR).set(localHudColor);
        savedConfig.get("practice", "realHudColor", PracticeHudConfig.DEFAULT_REAL_COLOR).set(realHudColor);
        savedConfig.get("practice", "includeYawPitch", false).set(includeYawPitch);
        savedConfig.save();
    }

    private double bounded(Configuration config, String name, double fallback, double min, double max, String description) {
        return bounded(config, "general", name, fallback, min, max, description);
    }

    private double bounded(Configuration config, String category, String name, double fallback, double min, double max, String description) {
        Property property = config.get(category, name, fallback, description);
        double value = property.getDouble(fallback);
        boolean integral = name.equals("coordinatePrecision") || name.equals("directCommandCooldownTicks")
                || name.equals("emeraldSlot") || name.equals("redDyeSlot");
        if (!Double.isFinite(value) || value < min || value > max || (integral && value != Math.floor(value))) {
            property.set(fallback); corrected = true; return fallback;
        }
        try { Double.parseDouble(property.getString()); }
        catch (NumberFormatException e) { property.set(fallback); corrected = true; }
        return value;
    }
}
