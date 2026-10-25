package io.github.suunxh.housingteleporthelper.core;

/** Validates the actual command coordinates, including a rounded surface fallback. */
public final class TeleportPreparation {
    public static final class UnsafeCoordinatesException extends IllegalArgumentException { }
    private final TeleportCommandFormatter formatter = new TeleportCommandFormatter();

    public TeleportCommandFormatter.Formatted prepare(WorldView world, DestinationValidator validator,
            Destination destination, String template, int precision, boolean integerOnly) {
        TeleportCommandFormatter.Formatted command = formatter.format(template, destination, precision, integerOnly);
        if (validator.acceptsCoordinates(world, destination, command.coordinates)) return command;
        if (!destination.pressurePlate && destination.kind != Destination.Kind.RAW) {
            Destination raw = validator.rawTarget(world, destination.blockX, destination.blockY, destination.blockZ);
            if (raw != null) {
                command = formatter.format(template, raw, precision, integerOnly);
                if (validator.acceptsCoordinates(world, raw, command.coordinates)) return command;
            }
        }
        throw new UnsafeCoordinatesException();
    }
}
