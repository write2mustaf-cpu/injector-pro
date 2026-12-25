package x.h0000000000000000.inj;

/**
 * Frequency decision, kept free of Android types so the whole table can be unit tested.
 *
 * <p>Every branch answers one question: may this dialog be shown now? Counters are owned by
 * {@link Store}; this class never mutates anything.</p>
 */
final class Schedule {

    static final String EVERY = "EVERY";
    static final String FIRST = "FIRST";
    static final String EVERY_N = "EVERY_N";
    static final String PER_VERSION = "PER_VERSION";
    static final String PER_DAY = "PER_DAY";
    static final String PER_SESSION = "PER_SESSION";

    private Schedule() {
    }

    static boolean shouldShow(
            String frequency,
            int everyN,
            long versionCode,
            int count,
            int attempts,
            long lastVersion,
            int lastDay,
            int today,
            boolean sessionShown,
            boolean neverAgain) {
        if (neverAgain) {
            return false;
        }
        String mode = frequency == null ? EVERY : frequency;
        if (FIRST.equals(mode)) {
            return count == 0;
        }
        if (EVERY_N.equals(mode)) {
            // Counted per attempt: counting shows would freeze the counter once one is suppressed.
            int n = Math.max(1, everyN);
            return (Math.max(1, attempts) - 1) % n == 0;
        }
        if (PER_VERSION.equals(mode)) {
            return lastVersion != versionCode;
        }
        if (PER_DAY.equals(mode)) {
            return lastDay != today;
        }
        if (PER_SESSION.equals(mode)) {
            return !sessionShown;
        }
        return true;
    }
}
