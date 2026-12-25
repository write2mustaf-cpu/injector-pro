package x.h0000000000000000.inj;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TriggersTest {

    @Test
    public void emptyTargetListCoversEveryScreen() {
        Cfg cfg = Cfg.parse("{\"targets\":[]}");
        assertTrue(Triggers.isTargeted(cfg, "com.example.MainActivity"));
        assertTrue(Triggers.isTargeted(cfg, "com.example.Settings"));
    }

    @Test
    public void missingTargetListCoversEveryScreen() {
        Cfg cfg = Cfg.parse("{}");
        assertTrue(Triggers.isTargeted(cfg, "com.example.MainActivity"));
    }

    @Test
    public void listedScreenIsTargeted() {
        Cfg cfg = Cfg.parse("{\"targets\":[\"com.example.MainActivity\",\"com.example.Pay\"]}");
        assertTrue(Triggers.isTargeted(cfg, "com.example.Pay"));
    }

    @Test
    public void unlistedScreenIsNotTargeted() {
        Cfg cfg = Cfg.parse("{\"targets\":[\"com.example.MainActivity\"]}");
        assertFalse(Triggers.isTargeted(cfg, "com.example.Other"));
    }

    @Test
    public void missingConfigOrNameIsNeverTargeted() {
        assertFalse(Triggers.isTargeted(null, "com.example.MainActivity"));
        assertFalse(Triggers.isTargeted(Cfg.parse("{}"), null));
    }
}
