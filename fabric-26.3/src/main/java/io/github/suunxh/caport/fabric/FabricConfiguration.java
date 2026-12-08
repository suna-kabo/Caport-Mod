package io.github.suunxh.caport.fabric;

import io.github.suunxh.housingteleporthelper.core.*;
import java.io.*;
import java.nio.file.*;

public final class FabricConfiguration {
    public double targetRange, plateRange, coneHalfAngle, hudX, hudY;
    public int precision, cooldownTicks, emeraldSlot, redDyeSlot, localHudColor, realHudColor;
    public String commandTemplate;
    public boolean integerOnly, feedback, onboardingShown, hudEnabled, includeYawPitch;
    private final Path file;
    private final java.util.Properties properties = new java.util.Properties();

    public FabricConfiguration(Path file) {
        this.file = file;
        try {
            if (Files.exists(file)) try (InputStream in = Files.newInputStream(file)) { properties.load(in); }
        } catch (IOException e) { throw new UncheckedIOException(e); }

        targetRange = number("targetBlockRange", 128, 1, 256, false);
        if (number("targetRangeDefaultsVersion", 0, 0, Integer.MAX_VALUE, true) < 1) {
            if (targetRange == 100.0) targetRange = 128.0;
            properties.setProperty("targetRangeDefaultsVersion", "1");
        }
        plateRange = number("pressurePlateRange", 64, 1, 64, false);
        coneHalfAngle = number("pressurePlateConeHalfAngle", 30, 1, 89, false);
        precision = (int) number("coordinatePrecision", 5, 0, 8, true);
        cooldownTicks = (int) number("directCommandCooldownTicks", CommandDelivery.DEFAULT_COOLDOWN_TICKS, 0, 1200, true);
        int cdVer = (int) number("cooldownDefaultsVersion", 0, 0, Integer.MAX_VALUE, true);
        if (cdVer < 2) {
            if ((cdVer == 0 && cooldownTicks == 20) || cooldownTicks == 4) cooldownTicks = CommandDelivery.DEFAULT_COOLDOWN_TICKS;
            properties.setProperty("cooldownDefaultsVersion", "2");
        }
        integerOnly = flag("integerCoordinates", false);
        feedback = flag("feedbackMessages", true);
        onboardingShown = flag("onboardingShown", false);
        commandTemplate = properties.getProperty("commandTemplate", TeleportCommandFormatter.DEFAULT_TEMPLATE);
        if (!TeleportCommandFormatter.validTemplate(commandTemplate)) commandTemplate = TeleportCommandFormatter.DEFAULT_TEMPLATE;

        emeraldSlot = (int) number("emeraldSlot", PracticeHudConfig.DEFAULT_EMERALD_SLOT, 1, 9, true);
        redDyeSlot = PracticeHudConfig.resolveDistinctSlot(
                (int) number("redDyeSlot", PracticeHudConfig.DEFAULT_RED_DYE_SLOT, 1, 9, true), emeraldSlot);
        hudEnabled = flag("hudEnabled", true);
        hudX = number("hudX", PracticeHudConfig.DEFAULT_HUD_X, 0.0, 1.0, false);
        hudY = number("hudY", PracticeHudConfig.DEFAULT_HUD_Y, 0.0, 1.0, false);
        localHudColor = PracticeHudConfig.sanitizeColor(
                (int) number("localHudColor", PracticeHudConfig.DEFAULT_LOCAL_COLOR, 0, 0xFFFFFF, true),
                PracticeHudConfig.DEFAULT_LOCAL_COLOR);
        realHudColor = PracticeHudConfig.sanitizeColor(
                (int) number("realHudColor", PracticeHudConfig.DEFAULT_REAL_COLOR, 0, 0xFFFFFF, true),
                PracticeHudConfig.DEFAULT_REAL_COLOR);
        includeYawPitch = flag("includeYawPitch", false);

        save();
    }

    private double number(String key, double fallback, double min, double max, boolean integer) {
        try {
            double n = Double.parseDouble(properties.getProperty(key, Double.toString(fallback)));
            return Double.isFinite(n) && n >= min && n <= max && (!integer || n == Math.floor(n)) ? n : fallback;
        } catch (NumberFormatException e) { return fallback; }
    }

    private boolean flag(String key, boolean fallback) {
        String value = properties.getProperty(key, Boolean.toString(fallback));
        return value.equalsIgnoreCase("true") ? true : value.equalsIgnoreCase("false") ? false : fallback;
    }

    public void save() {
        targetRange = Math.max(1.0, Math.min(256.0, targetRange));
        cooldownTicks = Math.max(0, Math.min(1200, cooldownTicks));
        emeraldSlot = PracticeHudConfig.clampSlot(emeraldSlot, PracticeHudConfig.DEFAULT_EMERALD_SLOT);
        redDyeSlot = PracticeHudConfig.resolveDistinctSlot(redDyeSlot, emeraldSlot);
        hudX = PracticeHudConfig.clampNormalized(hudX, PracticeHudConfig.DEFAULT_HUD_X);
        hudY = PracticeHudConfig.clampNormalized(hudY, PracticeHudConfig.DEFAULT_HUD_Y);
        localHudColor = PracticeHudConfig.sanitizeColor(localHudColor, PracticeHudConfig.DEFAULT_LOCAL_COLOR);
        realHudColor = PracticeHudConfig.sanitizeColor(realHudColor, PracticeHudConfig.DEFAULT_REAL_COLOR);

        properties.setProperty("targetBlockRange", Double.toString(targetRange));
        properties.setProperty("pressurePlateRange", Double.toString(plateRange));
        properties.setProperty("pressurePlateConeHalfAngle", Double.toString(coneHalfAngle));
        properties.setProperty("coordinatePrecision", Integer.toString(precision));
        properties.setProperty("directCommandCooldownTicks", Integer.toString(cooldownTicks));
        properties.setProperty("integerCoordinates", Boolean.toString(integerOnly));
        properties.setProperty("feedbackMessages", Boolean.toString(feedback));
        properties.setProperty("onboardingShown", Boolean.toString(onboardingShown));
        properties.setProperty("commandTemplate", commandTemplate);
        properties.setProperty("emeraldSlot", Integer.toString(emeraldSlot));
        properties.setProperty("redDyeSlot", Integer.toString(redDyeSlot));
        properties.setProperty("hudEnabled", Boolean.toString(hudEnabled));
        properties.setProperty("hudX", Double.toString(hudX));
        properties.setProperty("hudY", Double.toString(hudY));
        properties.setProperty("localHudColor", Integer.toString(localHudColor));
        properties.setProperty("realHudColor", Integer.toString(realHudColor));
        properties.setProperty("includeYawPitch", Boolean.toString(includeYawPitch));
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path tmp = Files.createTempFile(file.toAbsolutePath().getParent(), "caport-", ".tmp");
            try {
                try (OutputStream out = Files.newOutputStream(tmp)) { properties.store(out, "caport settings"); }
                try { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
                catch (AtomicMoveNotSupportedException e) { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); }
            } finally { Files.deleteIfExists(tmp); }
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
