package io.github.suunxh.caport.fabric;

import io.github.suunxh.housingteleporthelper.core.*;
import java.io.*;
import java.nio.file.*;

public final class FabricConfiguration implements CaportEngine.ConfigView {
    public double targetRange, plateRange, coneHalfAngle, hudX, hudY, freecamSpeed = PracticeHudConfig.DEFAULT_FREECAM_SPEED;
    public int precision, cooldownTicks, emeraldSlot, redDyeSlot, slimeballSlot, localHudColor, realHudColor;
    public String commandTemplate;
    public boolean integerOnly, feedback, hudEnabled, localFlightEnabled = true;
    private final Path file;
    private final java.util.Properties properties = new java.util.Properties();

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
    @Override public boolean corrected() { return false; }
    @Override public boolean localFlightEnabled() { return localFlightEnabled; }
    @Override public void setLocalFlightEnabled(boolean enabled) { localFlightEnabled = enabled; save(); }
    @Override public double freecamSpeed() { return freecamSpeed; }

    public FabricConfiguration(Path file) {
        this.file = file;
        try {
            if (Files.exists(file)) try (InputStream in = Files.newInputStream(file)) { properties.load(in); }
        } catch (IOException e) { throw new UncheckedIOException(e); }

        targetRange = num("targetBlockRange", 128, 1, 256, false);
        if (num("targetRangeDefaultsVersion", 0, 0, Integer.MAX_VALUE, true) < 1) {
            if (targetRange == 100.0) targetRange = 128.0;
            properties.setProperty("targetRangeDefaultsVersion", "1");
        }
        plateRange = num("pressurePlateRange", 64, 1, 64, false);
        coneHalfAngle = num("pressurePlateConeHalfAngle", 30, 1, 89, false);
        precision = (int) num("coordinatePrecision", 5, 0, 8, true);
        cooldownTicks = (int) num("directCommandCooldownTicks", CommandDelivery.DEFAULT_COOLDOWN_TICKS, 0, 1200, true);
        int cdVer = (int) num("cooldownDefaultsVersion", 0, 0, Integer.MAX_VALUE, true);
        if (cdVer < 2) {
            if ((cdVer == 0 && cooldownTicks == 20) || cooldownTicks == 4) cooldownTicks = CommandDelivery.DEFAULT_COOLDOWN_TICKS;
            properties.setProperty("cooldownDefaultsVersion", "2");
        }
        integerOnly = flag("integerCoordinates", false);
        feedback = flag("feedbackMessages", true);
        commandTemplate = properties.getProperty("commandTemplate", TeleportCommandFormatter.DEFAULT_TEMPLATE);
        if (!TeleportCommandFormatter.validTemplate(commandTemplate)) commandTemplate = TeleportCommandFormatter.DEFAULT_TEMPLATE;

        emeraldSlot = (int) num("emeraldSlot", PracticeHudConfig.DEFAULT_EMERALD_SLOT, 1, 9, true);
        redDyeSlot = PracticeHudConfig.resolveDistinctSlot((int) num("redDyeSlot", PracticeHudConfig.DEFAULT_RED_DYE_SLOT, 1, 9, true), emeraldSlot);
        slimeballSlot = PracticeHudConfig.resolveDistinctSlot((int) num("slimeballSlot", PracticeHudConfig.DEFAULT_SLIMEBALL_SLOT, 1, 9, true), emeraldSlot, redDyeSlot);
        hudEnabled = flag("hudEnabled", true);
        localFlightEnabled = flag("localFlightEnabled", true);
        freecamSpeed = num("freecamSpeed", PracticeHudConfig.DEFAULT_FREECAM_SPEED, 0.25, 5.0, false);
        hudX = num("hudX", PracticeHudConfig.DEFAULT_HUD_X, 0.0, 1.0, false);
        hudY = num("hudY", PracticeHudConfig.DEFAULT_HUD_Y, 0.0, 1.0, false);
        localHudColor = PracticeHudConfig.sanitizeColor((int) num("localHudColor", PracticeHudConfig.DEFAULT_LOCAL_COLOR, 0, 0xFFFFFF, true), PracticeHudConfig.DEFAULT_LOCAL_COLOR);
        realHudColor = PracticeHudConfig.sanitizeColor((int) num("realHudColor", PracticeHudConfig.DEFAULT_REAL_COLOR, 0, 0xFFFFFF, true), PracticeHudConfig.DEFAULT_REAL_COLOR);
        save();
    }

    private double num(String key, double def, double min, double max, boolean integer) {
        try {
            double n = Double.parseDouble(properties.getProperty(key, Double.toString(def)));
            return Double.isFinite(n) && n >= min && n <= max && (!integer || n == Math.floor(n)) ? n : def;
        } catch (NumberFormatException e) { return def; }
    }

    private boolean flag(String key, boolean def) {
        String v = properties.getProperty(key, Boolean.toString(def));
        return v.equalsIgnoreCase("true") || (!v.equalsIgnoreCase("false") && def);
    }

    public void save() {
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
        String[][] kv = {
            {"targetBlockRange", Double.toString(targetRange)}, {"pressurePlateRange", Double.toString(plateRange)},
            {"pressurePlateConeHalfAngle", Double.toString(coneHalfAngle)}, {"coordinatePrecision", Integer.toString(precision)},
            {"directCommandCooldownTicks", Integer.toString(cooldownTicks)}, {"integerCoordinates", Boolean.toString(integerOnly)},
            {"feedbackMessages", Boolean.toString(feedback)}, {"commandTemplate", commandTemplate},
            {"emeraldSlot", Integer.toString(emeraldSlot)}, {"redDyeSlot", Integer.toString(redDyeSlot)},
            {"slimeballSlot", Integer.toString(slimeballSlot)},
            {"hudEnabled", Boolean.toString(hudEnabled)}, {"localFlightEnabled", Boolean.toString(localFlightEnabled)},
            {"freecamSpeed", Double.toString(freecamSpeed)}, {"hudX", Double.toString(hudX)}, {"hudY", Double.toString(hudY)},
            {"localHudColor", Integer.toString(localHudColor)}, {"realHudColor", Integer.toString(realHudColor)}
        };
        for (String[] pair : kv) properties.setProperty(pair[0], pair[1]);
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path tmp = Files.createTempFile(file.toAbsolutePath().getParent(), "caport-", ".tmp");
            try (OutputStream out = Files.newOutputStream(tmp)) { properties.store(out, "caport settings"); }
            try { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); }
            finally { Files.deleteIfExists(tmp); }
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
