public final class SeasonCalendarTest {
    static int pass = 0, fail = 0;
    static void check(String label, boolean ok) {
        System.out.printf("%s %s%n", ok ? "PASS" : "FAIL", label);
        if (ok) pass++; else fail++;
    }
    public static void main(String[] args) {
        SeasonCalendar c = new SeasonCalendar(3, Season.SPRING);
        check("day 0 spring", c.season(0) == Season.SPRING);
        check("day 3 summer", c.season(3) == Season.SUMMER);
        check("day 6 autumn", c.season(6) == Season.AUTUMN);
        check("day 9 winter", c.season(9) == Season.WINTER);
        check("day 12 wraps", c.season(12) == Season.SPRING);
        check("progress 0", c.progress(0) == 0.0);
        check("progress half", Math.abs(c.progress(1) - 1.0 / 3.0) < 1e-9);
        check("season day 1", c.seasonDay(0) == 1);
        check("season day 3", c.seasonDay(2) == 3);
        check("next 3", c.daysUntilNext(0) == 3);
        check("year length", c.yearLength() == 12);
        SeasonCalendar winter = new SeasonCalendar(28, Season.WINTER);
        check("winter start", winter.season(0) == Season.WINTER);
        check("winter next", winter.season(28) == Season.SPRING);
        System.out.println("Resumo: " + pass + " PASS · " + fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
