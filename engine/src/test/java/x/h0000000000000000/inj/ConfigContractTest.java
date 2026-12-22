package x.h0000000000000000.inj;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.haqinpro.engine.ConfigJsonFixture;

import org.junit.Test;

/**
 * Contract test between the engine and the runtime that ships inside the APK.
 *
 * The JSON below is produced by the real pipeline code (`PayloadConfig.build`), and it is parsed by
 * the real payload parser (`Cfg.parse`) — the same class that is dexed into the injected package.
 * A renamed field on either side fails here instead of silently showing nothing on the device.
 */
public class ConfigContractTest {

    private static Cfg parsed() {
        return Cfg.parse(ConfigJsonFixture.json());
    }

    @Test
    public void packageAndTargetsSurviveTheRoundTrip() {
        Cfg cfg = parsed();
        assertEquals(ConfigJsonFixture.PAYLOAD_PACKAGE, cfg.pkg);
        assertEquals(1, cfg.targets.size());
        assertEquals(ConfigJsonFixture.TARGET, cfg.targets.get(0));
    }

    @Test
    public void dialogVisualsArriveExactly() {
        Cfg.Dialog dialog = parsed().dialog;
        assertNotNull("لم يُقرأ الدايلوك", dialog);
        assertEquals(ConfigJsonFixture.TITLE, dialog.title);
        assertEquals(ConfigJsonFixture.MESSAGE, dialog.message);
        assertEquals(ConfigJsonFixture.ICON, dialog.icon);
        assertEquals(0xFF112233, dialog.bg);
        assertEquals(0xFF445566, dialog.fg);
        assertEquals(0xFF778899, dialog.accent);
        assertEquals(ConfigJsonFixture.CORNER, dialog.cornerDp);
        assertEquals(ConfigJsonFixture.ELEVATION, dialog.elevationDp);
        assertEquals(ConfigJsonFixture.TEXT_SIZE, dialog.textSizeSp);
        assertFalse("قابلية الإغلاق لم تصل", dialog.cancelable);
        assertTrue("خانة لا تعرض مجدداً لم تصل", dialog.dontShowAgain);
    }

    @Test
    public void triggerConditionsArriveExactly() {
        Cfg.Dialog dialog = parsed().dialog;
        assertEquals("EXIT", dialog.when);
        assertEquals("EVERY_N", dialog.frequency);
        assertEquals(ConfigJsonFixture.EVERY_N, dialog.everyN);
        assertEquals(ConfigJsonFixture.DELAY, dialog.delaySeconds);
        assertTrue("الشرط عند الخروج لم يصل", parsed().onExit);
        assertFalse(parsed().onOpen);
    }

    @Test
    public void buttonChainArrivesExactly() {
        Cfg.Dialog dialog = parsed().dialog;
        assertEquals(1, dialog.buttons.size());
        Cfg.Btn button = dialog.buttons.get(0);
        assertEquals(ConfigJsonFixture.BUTTON_LABEL, button.label);
        assertEquals("URL", button.action);
        assertEquals(ConfigJsonFixture.BUTTON_URL, button.value);
        assertTrue("زر رئيسي لم يصل كرئيسي", button.primary);
        assertTrue("سلسلة الأحداث لم تصل", button.hasChain());
        assertEquals("URL", button.events.get(0).type);
        assertEquals(ConfigJsonFixture.BUTTON_URL, button.events.get(0).value);
    }

    @Test
    public void extraDialogsAreAddressableByIndex() {
        Cfg cfg = parsed();
        assertEquals(1, cfg.extras.size());
        assertEquals("ثانوي", cfg.extras.get(0).title);
        assertEquals("ثانوي", cfg.dialogAt(1).title);
        assertEquals(ConfigJsonFixture.TITLE, cfg.dialogAt(0).title);
    }

    @Test
    public void floatingButtonArrivesExactly() {
        Cfg.Fab fab = parsed().fab;
        assertNotNull("الزر العائم لم يُقرأ", fab);
        assertEquals("ROUNDED", fab.shape);
        assertEquals(ConfigJsonFixture.FAB_LABEL, fab.label);
        assertEquals("ACTIVITY", fab.action);
        assertEquals(ConfigJsonFixture.FAB_VALUE, fab.value);
        assertEquals(64, fab.alpha);
        assertEquals(ConfigJsonFixture.FAB_X, fab.x, 0.0001f);
        assertEquals(ConfigJsonFixture.FAB_Y, fab.y, 0.0001f);
        assertEquals(0xFFD9733B, fab.color);
    }

    @Test
    public void lockArrivesWithItsCredentials() {
        Cfg.Lock lock = parsed().lock;
        assertNotNull("القفل لم يُقرأ — قد يكون salt/verifier مفقوداً", lock);
        assertEquals("ALWAYS", lock.mode);
        assertTrue(lock.always());
        assertEquals("TEXT", lock.input);
        assertEquals(ConfigJsonFixture.LOCK_SALT, lock.salt);
        assertEquals(ConfigJsonFixture.LOCK_VERIFIER, lock.verifier);
        assertEquals(ConfigJsonFixture.LOCK_ITERATIONS, lock.iterations);
        assertTrue("البصمة لم تصل", lock.biometric);
        assertEquals(3, lock.steps.size());
    }

    @Test
    public void pageArrivesWithItsTitle() {
        Cfg.Page page = parsed().page;
        assertNotNull("الصفحة لم تُقرأ", page);
        assertEquals(ConfigJsonFixture.PAGE_TITLE, page.title);
        assertTrue(page.buttons.size() >= 1);
    }

    @Test
    public void emptySpecParsesToSafeDefaults() {
        Cfg cfg = Cfg.parse("{}");
        assertNotNull(cfg);
        assertEquals("", cfg.pkg);
        assertNull(cfg.dialog);
        assertNull(cfg.fab);
        assertNull(cfg.lock);
        assertNull(cfg.page);
        assertTrue(cfg.targets.isEmpty());
    }

    @Test
    public void hostileJsonNeverThrows() {
        String[] inputs = {
            "", "null", "[]", "{", "{\"dlg\":5}", "{\"dlg\":{\"b\":\"x\"}}",
            "{\"lock\":{\"iter\":-5,\"max\":0}}", "{\"btn\":{\"al\":-100,\"x\":\"nope\"}}",
            "{\"targets\":[1,2,3]}", "{\"dlg\":{\"b\":[null,1,{\"ev\":\"no\"}]}}",
        };
        for (String input : inputs) {
            // Null means "no config": the payload stays silent instead of crashing the host app.
            Cfg cfg = Cfg.parse(input);
            if (cfg != null) {
                cfg.dialogAt(0);
                cfg.dialogAt(5);
            }
        }
        assertNull("نص غير صالح يجب أن يُقرأ كعدم وجود إعدادات", Cfg.parse("{"));
        assertNull("نص غير صالح يجب أن يُقرأ كعدم وجود إعدادات", Cfg.parse(""));
        assertNull(Cfg.parse(null));
    }

    @Test
    public void clampingKeepsHostileNumbersSane() {
        Cfg cfg = Cfg.parse("{\"btn\":{\"al\":-100,\"x\":\"nope\"},"
                + "\"dlg\":{\"n\":0,\"dl\":-9,\"b\":[{\"s\":1}]},"
                + "\"lock\":{\"iter\":-5,\"max\":0,\"salt\":\"a\",\"ver\":\"b\"}}");
        assertNotNull(cfg);
        assertEquals(10, cfg.fab.alpha);
        assertEquals(1, cfg.dialog.everyN);
        assertEquals(0, cfg.dialog.delaySeconds);
        assertEquals(1000, cfg.lock.iterations);
        assertEquals(1, cfg.lock.maxAttempts);
    }
}
