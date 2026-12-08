package io.github.suunxh.housingteleporthelper.core;

public final class TeleportPreparation {
    public static final class UnsafeCoordinatesException extends IllegalArgumentException { }
    private final TeleportCommandFormatter formatter = new TeleportCommandFormatter();

    public TeleportCommandFormatter.Formatted prepare(WorldView world, DestinationValidator validator,
            Destination dest, String template, int precision, boolean integerOnly) {
        TeleportCommandFormatter.Formatted cmd = formatter.format(template, dest, precision, integerOnly);
        if (validator.acceptsCoordinates(world, dest, cmd.coordinates)) return cmd;
        if (!dest.pressurePlate && dest.kind != Destination.Kind.RAW) {
            Destination raw = validator.rawTarget(world, dest.blockX, dest.blockY, dest.blockZ);
            if (raw != null && validator.acceptsCoordinates(world, raw, (cmd = formatter.format(template, raw, precision, integerOnly)).coordinates))
                return cmd;
        }
        throw new UnsafeCoordinatesException();
    }
}
