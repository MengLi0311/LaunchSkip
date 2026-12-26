package local.launchskip;

/** Main-thread scheduler. Only an event can create work. All times are uptime ms. */
final class ScanPacer {
    static final int OPEN = 1, INSIDE = 2;
    static final long NONE = Long.MAX_VALUE;
    private static final long QUIET = 850;
    private static final int[] OPEN_GAPS = {250, 250, 250, 250, 400};
    private static final int[] INSIDE_GAPS = {1000, 1200, 1600, 2000};

    private static final class Task {
        final int[] gaps;
        long due = NONE, last = -1;
        int stage;
        Task(int[] gaps) { this.gaps = gaps; }

        void request(long now) {
            // Keep the first pending deadline even if changes never stop.
            long earliest = last < 0 ? now : Math.max(now, last + gaps[stage]);
            due = Math.min(due, earliest);
        }

        boolean take(long now) {
            if (due > now) return false;
            due = NONE;
            if (last >= 0 && stage < gaps.length - 1) stage++;
            last = now;
            return true;
        }

        void clear() {
            due = NONE;
            last = -1;
            stage = 0;
        }
    }

    private final Task opening = new Task(OPEN_GAPS), inside = new Task(INSIDE_GAPS);
    private long lastEvent = -1, openingUntil;

    void request(long now, long until, boolean inApp) {
        if (lastEvent >= 0 && now - lastEvent >= QUIET) {
            // A new change after silence deserves a prompt response. A trailing
            // check may just have run, so keep a short minimum separation.
            inside.stage = 0;
            if (inside.last >= 0 && now - inside.last >= QUIET) inside.clear();
        }
        lastEvent = now;
        openingUntil = until;
        if (now < until) opening.request(now);
        else opening.clear();
        if (inApp) inside.request(now);
        else inside.clear();
    }

    long next() { return Math.min(opening.due, inside.due); }

    int take(long now) {
        if (now >= openingUntil) opening.clear();
        int mask = opening.take(now) ? OPEN : 0;
        if (inside.take(now)) mask |= INSIDE;
        return mask;
    }

    void clear() {
        opening.clear();
        inside.clear();
        lastEvent = -1;
        openingUntil = 0;
    }
}
