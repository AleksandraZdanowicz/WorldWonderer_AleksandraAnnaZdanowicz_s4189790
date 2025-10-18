package flight;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * JUnit 5 tests for FlightSearch.runFlightSearch.
 * Covers:
 *  - All 11 conditions (boundary-focused)
 *  - "All valid" case with 4 combinations
 *  - Note 7: state must NOT change on validation failure; must commit on success.
 */
public class FlightSearchTest {

    private FlightSearch sut;
    private Clock fixedClock;
    private String TODAY, TOMORROW, DAY_AFTER;

    // Defaults for valid searches (lowercase per spec)
    private static final String DEP  = "mel";
    private static final String DEST = "pvg";

    @BeforeEach
    void setUp() {
        // Fix "today" so date tests are deterministic (2025-10-10)
        fixedClock = Clock.fixed(Instant.parse("2025-10-10T10:00:00Z"), ZoneId.of("UTC"));
        sut = new FlightSearch(fixedClock);

        var fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu");
        LocalDate today = LocalDate.now(fixedClock);
        TODAY     = today.format(fmt);
        TOMORROW  = today.plusDays(1).format(fmt);
        DAY_AFTER = today.plusDays(2).format(fmt);
    }

    // Helper: when invalid, object state must remain untouched
    private void assertStateUnchanged() {
        assertNull(sut.getDepartureDate());
        assertNull(sut.getReturnDate());
        assertNull(sut.getDepartureAirportCode());
        assertNull(sut.getDestinationAirportCode());
        assertNull(sut.getSeatingClass());
        assertEquals(0, sut.getAdultPassengerCount());
        assertEquals(0, sut.getChildPassengerCount());
        assertEquals(0, sut.getInfantPassengerCount());
        assertFalse(sut.isEmergencyRowSeating());
    }

    // Helper: a valid baseline call with params we can tweak
    private boolean callValidDefault(String cls, boolean emergency, int a, int c, int i) {
        return sut.runFlightSearch(TOMORROW, DEP, emergency, DAY_AFTER, DEST, cls, a, c, i);
    }

    // T01: Condition 1 - total passengers outside [1,9]
    @Test
    void totalPassengers_mustBeBetween1and9() {
        boolean r0  = sut.runFlightSearch(TOMORROW, DEP, false, DAY_AFTER, DEST, "economy", 0, 0, 0);
        assertFalse(r0);  assertStateUnchanged();

        boolean r10 = sut.runFlightSearch(TOMORROW, DEP, false, DAY_AFTER, DEST, "economy", 9, 1, 0);
        assertFalse(r10); assertStateUnchanged();
    }

    // T02: Condition 1 boundaries: 1 and 9 are valid
    @Test
    void totalPassengers_boundariesValid() {
        assertTrue(callValidDefault("economy", false, 1, 0, 0));
        assertEquals(TOMORROW, sut.getDepartureDate());
        assertEquals(1, sut.getAdultPassengerCount());

        sut = new FlightSearch(fixedClock); // fresh instance for next boundary
        assertTrue(callValidDefault("economy", false, 9, 0, 0));
        assertEquals(9, sut.getAdultPassengerCount());
    }

    // T03: Condition 2 - children cannot be emergency-row or first class
    @Test
    void children_restrictions() {
        boolean r1 = callValidDefault("economy", true, 1, 1, 0);
        assertFalse(r1); assertStateUnchanged();

        boolean r2 = callValidDefault("first", false, 1, 1, 0);
        assertFalse(r2); assertStateUnchanged();
    }

    // T04: Condition 3 - infants cannot be emergency-row or business class
    @Test
    void infants_restrictions() {
        boolean r1 = callValidDefault("economy", true, 1, 0, 1);
        assertFalse(r1); assertStateUnchanged();

        boolean r2 = callValidDefault("business", false, 1, 0, 1);
        assertFalse(r2); assertStateUnchanged();
    }

    // T05: Condition 4 - <= 2 children per adult
    @Test
    void children_maxTwoPerAdult() {
        boolean r1 = callValidDefault("economy", false, 1, 3, 0);
        assertFalse(r1); assertStateUnchanged();

        assertTrue(callValidDefault("economy", false, 2, 4, 0));
        assertEquals(4, sut.getChildPassengerCount());
    }

    // T06: Condition 5 - <= 1 infant per adult
    @Test
    void infants_maxOnePerAdult() {
        boolean r1 = callValidDefault("economy", false, 1, 0, 2);
        assertFalse(r1); assertStateUnchanged();

        sut = new FlightSearch(fixedClock);
        assertTrue(callValidDefault("economy", false, 2, 0, 2));
        assertEquals(2, sut.getInfantPassengerCount());
    }

    // T07: Condition 6 - departure not in the past
    @Test
    void departure_notInPast() {
        String yesterday = LocalDate.now(fixedClock).minusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu"));
        boolean r = sut.runFlightSearch(yesterday, DEP, false, DAY_AFTER, DEST, "economy", 1, 0, 0);
        assertFalse(r); assertStateUnchanged();

        assertTrue(callValidDefault("economy", false, 1, 0, 0));
        assertEquals(TOMORROW, sut.getDepartureDate());
    }

    // T08: Condition 7 - strict date validation (format + calendar)
    @Test
    void strictDateValidation() {
        boolean r1 = sut.runFlightSearch("31/04/2026", DEP, false, "02/05/2026", DEST, "economy", 1, 0, 0);
        assertFalse(r1); assertStateUnchanged();

        // Leap-year positive case (2024-02-29)
        sut = new FlightSearch(Clock.fixed(Instant.parse("2024-02-10T00:00:00Z"), ZoneId.of("UTC")));
        String dep = "29/02/2024"; String ret = "01/03/2024";
        boolean r2 = sut.runFlightSearch(dep, "mel", false, ret, "pvg", "economy", 1, 0, 0);
        assertTrue(r2);
        assertEquals(dep, sut.getDepartureDate());
        assertEquals(ret, sut.getReturnDate());
    }

    // T09: Condition 8 - return date not before departure
    @Test
    void returnDate_notBeforeDeparture() {
        boolean r1 = sut.runFlightSearch(TOMORROW, DEP, false, TODAY, DEST, "economy", 1, 0, 0);
        assertFalse(r1); assertStateUnchanged();

        assertTrue(callValidDefault("economy", false, 1, 0, 0));
        assertEquals(DAY_AFTER, sut.getReturnDate());
    }

    // T10: Condition 9 - seating class allowed
    @Test
    void seatingClass_allowedValues() {
        assertTrue(callValidDefault("economy", false, 1, 0, 0));
        sut = new FlightSearch(fixedClock);
        boolean r = callValidDefault("galactic", false, 1, 0, 0);
        assertFalse(r); assertStateUnchanged();
    }

    // T11: Condition 10 - emergency row only in economy
    @Test
    void emergencyOnlyInEconomy() {
        boolean r1 = callValidDefault("business", true, 1, 0, 0);
        assertFalse(r1); assertStateUnchanged();

        assertTrue(callValidDefault("economy", true, 1, 0, 0));
        assertTrue(sut.isEmergencyRowSeating());
    }

    // T12: Condition 11 - airports allowed and dep != dest
    @Test
    void airportCodes_validation() {
        boolean r1 = sut.runFlightSearch(TOMORROW, "mel", false, DAY_AFTER, "mel", "economy", 1, 0, 0);
        assertFalse(r1); assertStateUnchanged();

        boolean r2 = sut.runFlightSearch(TOMORROW, "xyz", false, DAY_AFTER, "pvg", "economy", 1, 0, 0);
        assertFalse(r2); assertStateUnchanged();
    }

    // T13: All-valid (4 combos)
    @Test
    void allValid_fourCombinations() {
        assertTrue(callValidDefault("economy", false, 2, 0, 0));
        sut = new FlightSearch(fixedClock);
        assertTrue(callValidDefault("economy", true, 2, 0, 0));
        sut = new FlightSearch(fixedClock);
        assertTrue(callValidDefault("premium economy", false, 2, 0, 0));
        sut = new FlightSearch(fixedClock);
        assertTrue(callValidDefault("business", false, 2, 0, 0));
    }
}
