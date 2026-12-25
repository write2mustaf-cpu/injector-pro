package x.h0000000000000000.inj;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.Window;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

/**
 * Runs the real payload classes on the JVM against a real Android activity.
 *
 * These cover the runtime rules that a dex-level test cannot see: when a back press is swallowed,
 * and whether a delayed dialog survives the screen that asked for it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class PayloadRuntimeTest {

    private static final String EXIT_CONFIG =
            "{\"onExit\":true,\"dlg\":{\"t\":\"عنوان\",\"m\":\"نص\",\"w\":\"EXIT\",\"f\":\"EVERY\"}}";

    private static KeyEvent back() {
        return new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK);
    }

    /**
     * Presses back through the window callback the payload installed, which is what the decor view
     * calls on a device; the JVM decor view does not forward key events on its own.
     */
    private static boolean pressBack(Activity activity) {
        Window.Callback callback = activity.getWindow().getCallback();
        return callback != null && callback.dispatchKeyEvent(back());
    }

    @Test
    public void backPressIsSwallowedWhenTheExitDialogAppears() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        Activity activity = controller.get();
        Cfg cfg = Cfg.parse(EXIT_CONFIG);
        assertNotNull(cfg);
        BackInterceptor.install(activity, cfg);

        assertTrue("الدايلوك غير قابل للعرض قبل الضغط", DialogController.canShow(activity, cfg, 0));
        assertTrue("الرجوع لم يُعترض رغم أن الدايلوك سيظهر", pressBack(activity));
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull("لم يُنشأ أي دايلوك", dialog);
        assertTrue("الدايلوك لم يُعرض", dialog.isShowing());
    }

    @Test
    public void backPressIsForwardedWhenNothingWouldShow() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        Activity activity = controller.get();
        Store.setNeverAgain(activity);
        Cfg cfg = Cfg.parse(EXIT_CONFIG);
        assertNotNull(cfg);
        BackInterceptor.install(activity, cfg);

        assertFalse("الرجوع ابتُلع بلا دايلوك: الضغطة الأولى ستصبح بلا أثر",
                pressBack(activity));
    }

    @Test
    public void backPressIsForwardedOnTheSecondTry() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        Activity activity = controller.get();
        Cfg cfg = Cfg.parse(EXIT_CONFIG);
        assertNotNull(cfg);
        BackInterceptor.install(activity, cfg);

        assertTrue(pressBack(activity));
        assertFalse("الدايلوك يُعرض مرة واحدة، ثم يعود الرجوع للنظام",
                pressBack(activity));
    }

    @Test
    public void delayedDialogIsDroppedWhenTheScreenDiesFirst() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        Activity activity = controller.get();
        Cfg cfg = Cfg.parse("{\"dlg\":{\"t\":\"عنوان\",\"m\":\"نص\",\"dl\":5}}");
        assertNotNull(cfg);

        DialogController.show(activity, cfg, false);
        controller.pause().stop().destroy();

        ShadowLooper.idleMainLooper(6, java.util.concurrent.TimeUnit.SECONDS);

        assertFalse("دايلوك ظهر بعد موت الشاشة", DialogController.canShow(activity, cfg, 0));
    }

    @Test
    public void predictiveBackRegistrationSurvivesOnAndroid13() {
        ActivityController<Activity> controller = Robolectric.buildActivity(Activity.class).setup();
        Activity activity = controller.get();
        Cfg cfg = Cfg.parse(EXIT_CONFIG);
        assertNotNull(cfg);
        // Registration is reflective; on a JVM it may be a no-op, but it must never throw into the
        // host and must leave the key-event path working.
        BackInterceptor.install(activity, cfg);
        BackInterceptor.install(activity, cfg);
        assertTrue(pressBack(activity));
        Context context = activity.getApplicationContext();
        assertNotNull(context);
        assertNotNull(Looper.getMainLooper());
    }
}
