package io.github.suunxh.housingteleporthelper.core;

public final class WorldJoinNotice {
    private Object previousConnection;
    private boolean pending;

    public boolean shouldShow(Object connectionKey, boolean playerReady) {
        if (connectionKey != previousConnection) { previousConnection = connectionKey; pending = connectionKey != null; }
        if (!pending || !playerReady) return false;
        pending = false;
        return true;
    }
}
