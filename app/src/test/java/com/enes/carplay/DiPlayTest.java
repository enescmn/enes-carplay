package com.enes.carplay;

import static org.junit.Assert.*;
import org.junit.Test;

public class DiPlayTest {
    private static final String OK = DiPlay.CERT_SHA256;

    @Test public void missingWins() { assertEquals(DiPlay.State.MISSING, DiPlay.state(false, null, null)); }
    @Test public void wrongSignerIsNeverTrusted() {
        assertEquals(DiPlay.State.FOREIGN, DiPlay.state(true, "00", "9.9.9"));
        assertEquals(DiPlay.State.FOREIGN, DiPlay.state(true, null, "0.2.23"));
    }
    @Test public void versionBeforeMiuiFixIsOld() {
        assertEquals(DiPlay.State.OLD, DiPlay.state(true, OK, "0.2.18"));
        assertEquals(DiPlay.State.OLD, DiPlay.state(true, OK, "0.2.9"));
    }
    @Test public void currentVersionIsAccepted() {
        assertEquals(DiPlay.State.OK, DiPlay.state(true, OK.toUpperCase(java.util.Locale.ROOT), "0.2.23"));
        assertEquals(DiPlay.State.OK, DiPlay.state(true, OK, "0.2.19"));
        assertEquals(DiPlay.State.OK, DiPlay.state(true, OK, "1.0"));
    }
    @Test public void badVersionTextDoesNotCrash() {
        assertEquals(DiPlay.State.OLD, DiPlay.state(true, OK, "beta"));
        assertEquals(0, DiPlay.compareVersions("0.2.19-test", "0.2.19"));
    }
}
