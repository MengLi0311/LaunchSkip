package local.launchskip;

import java.util.Locale;

/** Virtual-time workload. Counts planned work, not CPU time, frame drops or clicks. */
public final class PaceChecks {
    private static final int OPEN = 1, INSIDE = 2;
    private static final long NONE = Long.MAX_VALUE;
    // Nonzero uptime keeps the absolute deadline distinct from "not opening".
    private static final long START = 20_000L, UNTIL = START + 8_000L, END = START + 60_000L;
    private static final long OPEN_LIMIT = 600L, INSIDE_LIMIT = 2_500L;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static final class Counts {
        int rounds, searches;
        void record(int mask) {
            if (mask == 0) return;
            rounds++;
            searches += 2 * Integer.bitCount(mask);
        }
    }

    // 2.0 keeps one callback for both tasks. A callback checks eligibility again
    // when it runs. Successful searches, clicks and execution costs are excluded.
    private static final class Legacy {
        long last = 0, due = NONE;

        int step(long now, int allowed, boolean event) {
            if (event && allowed != 0) {
                long earliest = last + ((allowed & OPEN) != 0 ? 165L : 560L);
                if (now >= earliest) due = now;
                else if (due == NONE) due = earliest;
            }
            if (due > now) return 0;
            due = NONE;
            if (allowed != 0) last = now;
            return allowed;
        }
    }

    // Measure the oldest unserved change. Replacing it on every new event
    // would hide starvation in a continuously changing window.
    private static final class Wait {
        long first = NONE, worst = 0;
        int served;
        void step(long now, boolean event, boolean ran, boolean allowed) {
            if (!allowed) { first = NONE; return; }
            if (event && first == NONE) first = now;
            if (first != NONE) worst = Math.max(worst, now - first);
            if (ran) {
                check(first != NONE, "Unexpected polling with no waiting event");
                first = NONE;
                served++;
            }
        }
    }

    private static double reduction(int before, int after) {
        return 100.0 * (before - after) / before;
    }

    private static void replay(String name, int mode) {
        Legacy legacy = new Legacy();
        ScanPacer pacer = new ScanPacer();
        Counts before = new Counts(), after = new Counts();
        Wait openWait = new Wait(), inWait = new Wait();
        boolean inside = (mode & INSIDE) != 0;

        // Replay t = 0..59,999 ms. If an event and a timer coincide, merge
        // them into the same round for both schedulers. No post-minute drain.
        for (long now = START; now < END; now++) {
            boolean event = (now - START) % 100L == 0;
            boolean opening = (mode & OPEN) != 0 && now < UNTIL;
            int allowed = (opening ? OPEN : 0) | (inside ? INSIDE : 0);
            before.record(legacy.step(now, allowed, event));
            if (event && allowed != 0) pacer.request(now, opening ? UNTIL : 0L, inside);
            int mask = pacer.next() <= now ? pacer.take(now) : 0;
            check(pacer.next() > now, "Timer stuck at or before the current time");
            check((mask & ~allowed) == 0, "Expired or disabled task scheduled");
            after.record(mask);
            openWait.step(now, event, (mask & OPEN) != 0, opening);
            inWait.step(now, event, (mask & INSIDE) != 0, inside);
        }
        int expectedRounds = mode == OPEN ? 49 : mode == INSIDE ? 108 : 141;
        int expectedSearches = mode == OPEN ? 98 : mode == INSIDE ? 216 : 380;
        check(before.rounds == expectedRounds && before.searches == expectedSearches,
                "Unexpected 2.0 baseline for " + name);
        System.out.printf(Locale.ROOT,
                "%s: rounds %d -> %d (reduction %.1f%%), text searches %d -> %d (reduction %.1f%%)%n",
                name, before.rounds, after.rounds, reduction(before.rounds, after.rounds),
                before.searches, after.searches, reduction(before.searches, after.searches));
        if ((mode & OPEN) != 0) {
            System.out.println("  Opening max pending age in window: " + openWait.worst + " ms");
            check(openWait.served > 0, "Opening task starved");
        }
        if (inside) {
            System.out.println("  In-app max pending age in window: " + inWait.worst + " ms");
            check(inWait.served > 0, "In-app task starved");
        }
        check(openWait.worst <= OPEN_LIMIT, "Opening wait exceeded 600 ms");
        check(inWait.worst <= INSIDE_LIMIT, "In-app wait exceeded 2500 ms");
        check(after.rounds < before.rounds && after.searches < before.searches, "Work did not decrease");
    }

    private static long single(ScanPacer p, int mode, long now) {
        long limit = mode == OPEN ? OPEN_LIMIT : INSIDE_LIMIT;
        p.request(now, mode == OPEN ? UNTIL : 0L, mode == INSIDE);
        long due = Math.max(now, p.next());
        check(due <= now + limit, "Missing or late final event, mode " + mode);
        check(p.take(due) == mode, "Wrong single-mode task");
        check(p.next() == NONE, "Idle scheduler must not poll");
        return due;
    }

    private static void edges(int mode) {
        ScanPacer p = new ScanPacer();
        check(p.next() == NONE, "New scheduler must be idle");
        long first = single(p, mode, START);
        long last = single(p, mode, first + 1L); // Burst ends immediately after this change.
        check(p.take(last + 60_000L) == 0, "Unexpected work during silence");

        p = new ScanPacer(); // Independent window-switch scenario.
        long next = single(p, mode, START);
        long change = next + 1;
        p.request(change, mode == OPEN ? UNTIL : 0L, mode == INSIDE);
        check(p.next() != NONE, "Missing pending work before window switch");
        p.clear();
        check(p.next() == NONE && p.take(change) == 0, "Old window survived clear");
        ScanPacer fresh = new ScanPacer();
        long deadline = mode == OPEN ? UNTIL : 0L;
        p.request(change, deadline, mode == INSIDE);
        fresh.request(change, deadline, mode == INSIDE);
        check(p.next() == fresh.next(), "Old throttle history crossed windows");
    }

    private static void expiry() {
        ScanPacer p = new ScanPacer();
        p.request(START, UNTIL, false);
        check(p.take(UNTIL) == 0 && p.next() == NONE, "Opening ran at its exclusive deadline");
        p.clear();
        p.request(START, UNTIL, true);
        check(p.take(UNTIL + 1L) == INSIDE, "Late callback must retain only the in-app task");
        check(p.next() == NONE, "Expired opening left a timer behind");
    }

    private static void switching() {
        ScanPacer p = new ScanPacer();
        p.request(START, UNTIL, true);
        check(p.take(START) == (OPEN | INSIDE), "Initial checks must be prompt");
        p.request(START+1, UNTIL, true);
        long openingDue = p.next();
        p.request(START+2, UNTIL, true);
        check(openingDue == p.next(), "Repeating events must not defer a check");
        check(p.take(openingDue-1) == 0 && p.take(openingDue) == OPEN, "Mixed rates");
        long inDue = p.next();
        check(inDue > openingDue && inDue < NONE, "In-app check not retained");
        p.request(openingDue+1, UNTIL, false);
        check(p.take(inDue) == OPEN && p.next() == NONE, "Disabled in-app check survived");
        p.request(inDue+1, UNTIL, true);
        p.request(inDue+2, 0, true);
        check(p.take(inDue+2) == INSIDE && p.next() == NONE, "Disabled opening check survived");
        p.request(inDue+3, 0, true);
        p.request(inDue+903, 0, true);
        check(p.take(inDue+903) == INSIDE && p.next() == NONE, "Slow restart after quiet");
    }

    public static void main(String[] args) {
        System.out.println("Virtual 60 s, changes every 100 ms, opening for 8 s, no hits.");
        System.out.println("2.0 -> candidate. One round per due batch, two text searches per task.");
        replay("Both modes", OPEN | INSIDE);
        replay("Opening only", OPEN);
        replay("In-app only", INSIDE);
        edges(OPEN);
        edges(INSIDE);
        expiry();
        switching();
        System.out.println("PASS: bounded waits, final events, no idle polling, window reset and expiry.");
    }
}
