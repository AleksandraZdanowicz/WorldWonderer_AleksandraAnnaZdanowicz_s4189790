package flight;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Objects;
import java.util.Set;

public class FlightSearch {
   private String  departureDate;
   private String  departureAirportCode;
   private boolean emergencyRowSeating;
   private String  returnDate;
   private String  destinationAirportCode; 
   private String  seatingClass;
   private int     adultPassengerCount;
   private int     childPassengerCount;
   private int     infantPassengerCount;

   private final Clock clock;

   private static final DateTimeFormatter DMY_STRICT = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

   private static final Set<String> ALLOWED_AIRPORTS = Set.of("syd", "mel", "lax", "cdg", "del", "pvg", "doh");

   private static final Set<String> ALLOWED_CLASSES = Set.of("economy", "premium economy", "business", "first");

   /** Default constructor uses the system clock */
   public FlightSearch() {this(Clock.systemDefaultZone());}

   /** Constructor that accepts a Clock for deterministic tests */
   public FlightSearch(Clock clock) {this.clock = Objects.requireNonNull(clock, "clock");}

   /** Strictly parse dd/MM/uuuu*/
   private LocalDate parseStrict(String dmy) {return LocalDate.parse(dmy, DMY_STRICT);}


   public boolean runFlightSearch(String departureDate,
      String departureAirportCode,
      boolean emergencyRowSeating,
      String returnDate,
      String destinationAirportCode,
      String seatingClass,
      int adultPassengerCount,
      int childPassengerCount,
      int infantPassengerCount) {

      // Condition 1: total passengers in [1, 9]
      int total = adultPassengerCount + childPassengerCount + infantPassengerCount;
      if (total < 1 || total > 9) return false;

      // Condition 2: children cannot be in emergency row or first class
      if (childPassengerCount > 0 && (emergencyRowSeating || "first".equals(seatingClass))) return false;

      // Condition 3: infants cannot be in emergency row or business class
      if (infantPassengerCount > 0 && (emergencyRowSeating || "business".equals(seatingClass))) return false;

      // Condition 4: at most 2 children per adult; must have at least one adult if any minors
      if (adultPassengerCount < 1 && (childPassengerCount > 0 || infantPassengerCount > 0)) return false;
      if (childPassengerCount > adultPassengerCount * 2) return false;

      // Condition 5: at most one infant per adult
      if (infantPassengerCount > adultPassengerCount) return false;

        // Conditions 6,7,8: strict dates + not in past + return >= departure
      final LocalDate dep, ret, today = LocalDate.now(clock);
      try {
            dep = parseStrict(departureDate);
            ret = parseStrict(returnDate);
      } catch (Exception ex) {
            return false; }

        // Condition 6: departure cannot be in the past (today allowed)
      if (dep.isBefore(today)) return false;

        // Condition 8: return date cannot be before departure date
      if (ret.isBefore(dep)) return false;

        // Condition 9: seating class must be one of the allowed values
      if (!ALLOWED_CLASSES.contains(seatingClass)) return false;

        // Condition 10: only economy can be emergency row
      if (emergencyRowSeating && !"economy".equals(seatingClass)) return false;


        // Condition 11: airports allowed and departure != destination
      if (!ALLOWED_AIRPORTS.contains(departureAirportCode) ||
            !ALLOWED_AIRPORTS.contains(destinationAirportCode)) return false;
      if (departureAirportCode.equals(destinationAirportCode)) return false;

      

      // Commit state
      this.departureDate = departureDate;
      this.departureAirportCode = departureAirportCode;
      this.emergencyRowSeating = emergencyRowSeating;
      this.returnDate = returnDate;
      this.destinationAirportCode = destinationAirportCode;
      this.seatingClass = seatingClass;
      this.adultPassengerCount = adultPassengerCount;
      this.childPassengerCount = childPassengerCount;
      this.infantPassengerCount = infantPassengerCount;

      return true;
   }


   public String  getDepartureDate()          { return departureDate; }
   public String  getReturnDate()             { return returnDate; }
   public String  getDepartureAirportCode()   { return departureAirportCode; }
   public String  getDestinationAirportCode() { return destinationAirportCode; }
   public boolean isEmergencyRowSeating()     { return emergencyRowSeating; }
   public String  getSeatingClass()           { return seatingClass; }
   public int     getAdultPassengerCount()    { return adultPassengerCount; }
   public int     getChildPassengerCount()    { return childPassengerCount; }
   public int     getInfantPassengerCount()   { return infantPassengerCount; }
}