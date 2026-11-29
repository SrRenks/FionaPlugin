/** Four-season calendar over the core server day. */
final class SeasonCalendar {
    static final Season[] ORDER = {Season.SPRING, Season.SUMMER, Season.AUTUMN, Season.WINTER};

    private final long daysPerSeason;
    private final int startIndex;

    SeasonCalendar(long daysPerSeason, Season start) {
        this.daysPerSeason = Math.max(1, daysPerSeason);
        this.startIndex = indexOf(start == null ? Season.SPRING : start);
    }

    static int indexOf(Season season) {
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == season) return i;
        return 0;
    }

    Season season(long day) {
        long year = Math.floorDiv(Math.max(0, day), daysPerSeason * ORDER.length);
        long within = Math.floorMod(Math.max(0, day), daysPerSeason * ORDER.length);
        long slot = within / daysPerSeason;
        return ORDER[(int) ((startIndex + slot) % ORDER.length)];
    }

    double progress(long day) {
        long within = Math.floorMod(Math.max(0, day), daysPerSeason);
        return within / (double) daysPerSeason;
    }

    long seasonDay(long day) {
        return Math.floorMod(Math.max(0, day), daysPerSeason) + 1;
    }

    long daysUntilNext(long day) {
        return daysPerSeason - Math.floorMod(Math.max(0, day), daysPerSeason);
    }

    long daysPerSeason() {
        return daysPerSeason;
    }

    long yearLength() {
        return daysPerSeason * ORDER.length;
    }
}
