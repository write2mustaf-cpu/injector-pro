package x.h0000000000000000.inj;

import java.util.List;

/**
 * Which screens the payload applies to.
 *
 * <p>Kept free of Android types so the rule can be unit tested off-device: an empty target list
 * means the whole app, a non-empty one means exactly those activity class names.</p>
 */
final class Triggers {

    private Triggers() {
    }

    static boolean isTargeted(Cfg cfg, String activityClassName) {
        if (cfg == null || activityClassName == null) {
            return false;
        }
        List<String> targets = cfg.targets;
        return targets == null || targets.isEmpty() || targets.contains(activityClassName);
    }
}
