package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.*;
import net.minecraftforge.common.config.*;
import java.io.File;

public final class ModConfiguration implements CaportEngine.ConfigView {
    public double targetRange, plateRange, coneHalfAngle, hudX, hudY, freecamSpeed = PracticeHudConfig.DEFAULT_FREECAM_SPEED;
    public int precision, cooldownTicks, emeraldSlot, redDyeSlot, slimeballSlot, localHudColor, realHudColor;
    public String commandTemplate;
    public boolean integerOnly, feedback, hudEnabled, corrected, localFlightEnabled = true;
    private Configuration savedConfig;

    @Override public double targetRange() { return targetRange; }
    @Override public double plateRange() { return plateRange; }
    @Override public double coneHalfAngle() { return coneHalfAngle; }
    @Override public int precision() { return precision; }
    @Override public int cooldownTicks() { return cooldownTicks; }
    @Override public boolean integerOnly() { return integerOnly; }
    @Override public String commandTemplate() { return commandTemplate; }
    @Override public int emeraldSlot() { return emeraldSlot; }
    @Override public int redDyeSlot() { return redDyeSlot; }
    @Override public int slimeballSlot() { return slimeballSlot; }
    @Override public boolean corrected() { return corrected; }
    @Override public boolean localFlightEnabled() { return localFlightEnabled; }
    @Override public void setLocalFlightEnabled(boolean enabled) { localFlightEnabled = enabled; save(); }
    @Override public double freecamSpeed() { return freecamSpeed; }

    public void load(File file) {
        Configuration c = savedConfig = new Configuration(file);
        c.load();
        targetRange = bounded(c, "general", "targetBlockRange", 128, 1, 256, "Dedicated targeting ray length; does not change interaction reach.");
        Property rv = c.get("general", "targetRangeDefaultsVersion", 0, "Internal target-range default migration version.");
        if (rv.getInt() < 1) {
            if (targetRange == 100.0) { targetRange = 128.0; c.get("general", "targetBlockRange", 128.0).set(128.0); }
            rv.set(1);
        }
        plateRange = bounded(c, "general", "pressurePlateRange", 64, 1, 64, "Maximum three-dimensional search distance (hard cap 64).");
        coneHalfAngle = bounded(c, "general", "pressurePlateConeHalfAngle", 30, 1, 89, "Horizontal cone half-angle in degrees; never includes blocks behind you.");
        precision = (int) bounded(c, "general", "coordinatePrecision", 5, 0, 8, "Decimal places, 0 through 8. Rounded destinations are revalidated.");
        cooldownTicks = (int) bounded(c, "general", "directCommandCooldownTicks", CommandDelivery.DEFAULT_COOLDOWN_TICKS, 0, 1200, "Shared block/plate direct-command cooldown.");
        Property cv = c.get("general", "cooldownDefaultsVersion", 0, "Internal cooldown-default migration version.");
        if (cv.getInt() < 2) {
            if ((cv.getInt() == 0 && cooldownTicks == 20) || cooldownTicks == 4) {
                cooldownTicks = CommandDelivery.DEFAULT_COOLDOWN_TICKS;
                c.get("general", "directCommandCooldownTicks", (double) cooldownTicks).set((double) cooldownTicks);
            }
            cv.set(2);
        }
        integerOnly = c.get("general", "integerCoordinates", false, "Floor coordinates to integers; fractional surfaces may be rejected as unsafe.").getBoolean();
        feedback = c.get("general", "feedbackMessages", true, "Show concise action feedback.").getBoolean();
        Property tpl = c.get("general", "commandTemplate", TeleportCommandFormatter.DEFAULT_TEMPLATE, "One chat command with exactly one each of {x}, {y}, {z}.");
        if (!TeleportCommandFormatter.validTemplate(commandTemplate = tpl.getString())) {
            commandTemplate = TeleportCommandFormatter.DEFAULT_TEMPLATE; tpl.set(commandTemplate); corrected = true;
        }
        emeraldSlot = (int) bounded(c, "practice", "emeraldSlot", PracticeHudConfig.DEFAULT_EMERALD_SLOT, 1, 9, "Virtual hotbar slot (1-9) for Emerald checkpoint save.");
        int rawRed = (int) bounded(c, "practice", "redDyeSlot", PracticeHudConfig.DEFAULT_RED_DYE_SLOT, 1, 9, "Virtual hotbar slot (1-9) for Red Dye checkpoint return.");
        if ((redDyeSlot = PracticeHudConfig.resolveDistinctSlot(rawRed, emeraldSlot)) != rawRed) {
            c.get("practice", "redDyeSlot", redDyeSlot).set(redDyeSlot); corrected = true;
        }
        int rawSlime = (int) bounded(c, "practice", "slimeballSlot", PracticeHudConfig.DEFAULT_SLIMEBALL_SLOT, 1, 9, "Virtual hotbar slot (1-9) for Slimeball Local Practice exit.");
        if ((slimeballSlot = PracticeHudConfig.resolveDistinctSlot(rawSlime, emeraldSlot, redDyeSlot)) != rawSlime) {
            c.get("practice", "slimeballSlot", slimeballSlot).set(slimeballSlot); corrected = true;
        }
        hudEnabled = c.get("practice", "hudEnabled", true, "Show practice mode HUD overlay.").getBoolean();
        localFlightEnabled = c.get("practice", "localFlightEnabled", true, "Allow creative flight in Local Practice mode.").getBoolean();
        freecamSpeed = bounded(c, "practice", "freecamSpeed", PracticeHudConfig.DEFAULT_FREECAM_SPEED, 0.25, 5.0, "Freecam flight speed multiplier (0.25-5.0).");
        hudX = bounded(c, "practice", "hudX", PracticeHudConfig.DEFAULT_HUD_X, 0.0, 1.0, "Normalized horizontal HUD position.");
        hudY = bounded(c, "practice", "hudY", PracticeHudConfig.DEFAULT_HUD_Y, 0.0, 1.0, "Normalized vertical HUD position.");
        localHudColor = sanitizeColorProp(c, "localHudColor", PracticeHudConfig.DEFAULT_LOCAL_COLOR);
        realHudColor = sanitizeColorProp(c, "realHudColor", PracticeHudConfig.DEFAULT_REAL_COLOR);
        if (c.hasChanged()) c.save();
    }

    private int sanitizeColorProp(Configuration c, String key, int def) {
        Property p = c.get("practice", key, def, "Bright RGB color for practice HUD.");
        int raw = p.getInt(def), clean = PracticeHudConfig.sanitizeColor(raw, def);
        if (raw != clean) { p.set(clean); corrected = true; }
        return clean;
    }

    public void save() {
        if (savedConfig == null) throw new IllegalStateException("Configuration has not loaded");
        targetRange = Math.max(1.0, Math.min(256.0, targetRange));
        cooldownTicks = Math.max(0, Math.min(1200, cooldownTicks));
        emeraldSlot = PracticeHudConfig.clampSlot(emeraldSlot, PracticeHudConfig.DEFAULT_EMERALD_SLOT);
        redDyeSlot = PracticeHudConfig.resolveDistinctSlot(redDyeSlot, emeraldSlot);
        slimeballSlot = PracticeHudConfig.resolveDistinctSlot(slimeballSlot, emeraldSlot, redDyeSlot);
        hudX = PracticeHudConfig.clampNormalized(hudX, PracticeHudConfig.DEFAULT_HUD_X);
        hudY = PracticeHudConfig.clampNormalized(hudY, PracticeHudConfig.DEFAULT_HUD_Y);
        freecamSpeed = PracticeHudConfig.clampFreecamSpeed(freecamSpeed, PracticeHudConfig.DEFAULT_FREECAM_SPEED);
        localHudColor = PracticeHudConfig.sanitizeColor(localHudColor, PracticeHudConfig.DEFAULT_LOCAL_COLOR);
        realHudColor = PracticeHudConfig.sanitizeColor(realHudColor, PracticeHudConfig.DEFAULT_REAL_COLOR);
        savedConfig.get("general", "targetBlockRange", 128.0).set(targetRange);
        savedConfig.get("general", "directCommandCooldownTicks", (double) cooldownTicks).set((double) cooldownTicks);
        savedConfig.get("practice", "emeraldSlot", PracticeHudConfig.DEFAULT_EMERALD_SLOT).set(emeraldSlot);
        savedConfig.get("practice", "redDyeSlot", PracticeHudConfig.DEFAULT_RED_DYE_SLOT).set(redDyeSlot);
        savedConfig.get("practice", "slimeballSlot", PracticeHudConfig.DEFAULT_SLIMEBALL_SLOT).set(slimeballSlot);
        savedConfig.get("practice", "hudEnabled", true).set(hudEnabled);
        savedConfig.get("practice", "localFlightEnabled", true).set(localFlightEnabled);
        savedConfig.get("practice", "freecamSpeed", PracticeHudConfig.DEFAULT_FREECAM_SPEED).set(freecamSpeed);
        savedConfig.get("practice", "hudX", PracticeHudConfig.DEFAULT_HUD_X).set(hudX);
        savedConfig.get("practice", "hudY", PracticeHudConfig.DEFAULT_HUD_Y).set(hudY);
        savedConfig.get("practice", "localHudColor", PracticeHudConfig.DEFAULT_LOCAL_COLOR).set(localHudColor);
        savedConfig.get("practice", "realHudColor", PracticeHudConfig.DEFAULT_REAL_COLOR).set(realHudColor);
        savedConfig.save();
    }

    private double bounded(Configuration c, String cat, String name, double def, double min, double max, String desc) {
        Property p = c.get(cat, name, def, desc);
        double v = p.getDouble(def);
        boolean integral = name.equals("coordinatePrecision") || name.equals("directCommandCooldownTicks")
                || name.equals("emeraldSlot") || name.equals("redDyeSlot") || name.equals("slimeballSlot");
        if (!Double.isFinite(v) || v < min || v > max || (integral && v != Math.floor(v))) {
            p.set(def); corrected = true; return def;
        }
        try { Double.parseDouble(p.getString()); } catch (NumberFormatException e) { p.set(def); corrected = true; }
        return v;
    }
}
