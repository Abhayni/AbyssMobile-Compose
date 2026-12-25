package com.mojang.text2speech;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import org.junit.Test;

public class NarratorTest {
    @Test
    public void silentNarratorNeverThrows() {
        Narrator narrator = Narrator.getNarrator();
        assertNotNull(narrator);
        assertNotNull(Narrator.EMPTY);
        assertNotNull(Narrator.LOGGER);
        narrator.say("x");
        narrator.say("x", true);
        narrator.say("x", true, 1f);
        narrator.clear();
        narrator.destroy();
        assertFalse(narrator.active());
        assertFalse(narrator.isActive());
    }

    /** Every public class of the library 1.17.9–1.18.11 has to exist: the stub takes its place, nothing stands behind it. */
    @Test
    public void everyLibraryClassIsHere() throws Exception {
        assertEquals(OperatingSystem.UNSUPPORTED, OperatingSystem.get());
        assertEquals(4, OperatingSystem.values().length);
        for (Narrator n : new Narrator[] {new NarratorLinux(), new NarratorWindows(), new NarratorMac()}) {
            n.say("x", true);
            n.say("x", true, 1f);
            n.clear();
            n.destroy();
            assertFalse(n.active());
        }
        assertNotNull(new Narrator.InitializeException("x"));
        assertNotNull(new Narrator.FatalException("x"));
    }
}
