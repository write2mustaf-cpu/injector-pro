package x.h0000000000000000.inj;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CfgTest {

    @Test
    public void triggerFlagsAreReadFromTheRoot() {
        Cfg cfg = Cfg.parse("{\"onOpen\":false,\"onExit\":false,\"onResume\":true,"
                + "\"onBackground\":true,\"targets\":[\"a.B\"]}");
        assertNotNull(cfg);
        assertTrue(cfg.onResume);
        assertTrue(cfg.onBackground);
        assertFalse(cfg.onOpen);
        assertFalse(cfg.onExit);
        assertEquals(1, cfg.targets.size());
    }

    @Test
    public void dialogCarriesFrequencyAndDelay() {
        Cfg cfg = Cfg.parse("{\"dlg\":{\"t\":\"عنوان\",\"m\":\"نص\",\"f\":\"PER_DAY\","
                + "\"n\":4,\"dl\":7}}");
        assertNotNull(cfg);
        assertNotNull(cfg.dialog);
        assertEquals("PER_DAY", cfg.dialog.frequency);
        assertEquals(4, cfg.dialog.everyN);
        assertEquals(7, cfg.dialog.delaySeconds);
    }

    @Test
    public void unknownKeysAreIgnored() {
        Cfg cfg = Cfg.parse("{\"onResume\":true,\"future\":{\"deep\":[1,2,3]}}");
        assertNotNull(cfg);
        assertTrue(cfg.onResume);
    }

    @Test
    public void malformedJsonYieldsNoConfigInsteadOfCrashing() {
        assertNull(Cfg.parse("not json at all"));
        assertNull(Cfg.parse(""));
        assertNull(Cfg.parse(null));
    }

    @Test
    public void missingFlagsDefaultToFalse() {
        Cfg cfg = Cfg.parse("{\"dlg\":{\"t\":\"x\"}}");
        assertNotNull(cfg);
        assertFalse(cfg.onResume);
        assertFalse(cfg.onBackground);
        assertFalse(cfg.onExit);
    }
}
