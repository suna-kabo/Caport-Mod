package io.github.suunxh.housingteleporthelper.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class WorldJoinNoticeTest {
    @Test public void waitsForPlayerAndAnnouncesOnlyOncePerConnection() {
        WorldJoinNotice notice = new WorldJoinNotice();
        Object conn = new Object();
        assertFalse(notice.shouldShow(null, false));
        assertFalse(notice.shouldShow(conn, false));
        assertTrue(notice.shouldShow(conn, true));
        assertFalse(notice.shouldShow(conn, true));
        assertFalse(notice.shouldShow(conn, false));
        assertFalse(notice.shouldShow(conn, true));
    }

    @Test public void reconnectAnnouncesOnceAgain() {
        WorldJoinNotice notice = new WorldJoinNotice();
        Object first = new Object(), second = new Object();
        assertTrue(notice.shouldShow(first, true));
        assertFalse(notice.shouldShow(first, true));
        assertFalse(notice.shouldShow(null, false));
        assertTrue(notice.shouldShow(second, true));
        assertFalse(notice.shouldShow(second, true));
    }

    @Test public void disconnectingBeforePlayerReadyDoesNotAnnounceOldConnection() {
        WorldJoinNotice notice = new WorldJoinNotice();
        assertFalse(notice.shouldShow(new Object(), false));
        assertFalse(notice.shouldShow(null, true));
        assertTrue(notice.shouldShow(new Object(), true));
    }
}
