package x.h0000000000000000.inj;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ScheduleTest {

    private static boolean show(String frequency, int everyN, int count, int attempts,
                                long lastVersion, long version, int lastDay, int day,
                                boolean session, boolean never) {
        return Schedule.shouldShow(frequency, everyN, version, count, attempts,
                lastVersion, lastDay, day, session, never);
    }

    @Test
    public void everyAlwaysShows() {
        assertTrue(show(Schedule.EVERY, 3, 9, 9, 5, 5, 7, 7, true, false));
    }

    @Test
    public void neverAgainWins() {
        assertFalse(show(Schedule.EVERY, 3, 0, 1, -1, 5, 0, 9, false, true));
    }

    @Test
    public void firstShowsOnlyBeforeTheFirstShow() {
        assertTrue(show(Schedule.FIRST, 3, 0, 1, -1, 5, 0, 9, false, false));
        assertFalse(show(Schedule.FIRST, 3, 1, 2, 5, 5, 9, 9, true, false));
    }

    @Test
    public void everyNShowsOnTheFirstAttemptAndThenEveryN() {
        int everyN = 3;
        boolean[] expected = {true, false, false, true, false, false, true};
        for (int attempt = 1; attempt <= expected.length; attempt++) {
            assertTrue("attempt " + attempt,
                    show(Schedule.EVERY_N, everyN, 0, attempt, -1, 5, 0, 9, false, false)
                            == expected[attempt - 1]);
        }
    }

    @Test
    public void perVersionComparesTheRecordedVersion() {
        assertTrue(show(Schedule.PER_VERSION, 3, 1, 1, 32, 33, 9, 9, true, false));
        assertFalse(show(Schedule.PER_VERSION, 3, 1, 1, 33, 33, 9, 9, true, false));
    }

    @Test
    public void perDayResetsWithTheCalendar() {
        int day = 2026 * 1000 + 354;
        assertTrue(show(Schedule.PER_DAY, 3, 4, 4, 33, 33, 0, day, true, false));
        assertFalse(show(Schedule.PER_DAY, 3, 4, 4, 33, 33, day, day, true, false));
        assertTrue("next day must show again",
                show(Schedule.PER_DAY, 3, 4, 4, 33, 33, day, day + 1, true, false));
    }

    @Test
    public void perSessionIgnoresPersistedCounters() {
        assertTrue(show(Schedule.PER_SESSION, 3, 7, 7, 33, 33, 9, 9, false, false));
        assertFalse(show(Schedule.PER_SESSION, 3, 7, 7, 33, 33, 9, 9, true, false));
    }

    @Test
    public void unknownFrequencyFallsBackToEvery() {
        assertTrue(show("SOMETHING_NEW", 3, 5, 5, 1, 2, 1, 2, true, false));
        assertTrue(show(null, 3, 5, 5, 1, 2, 1, 2, true, false));
    }
}
