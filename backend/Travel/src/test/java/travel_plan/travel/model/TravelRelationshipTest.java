package travel_plan.travel.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class TravelRelationshipTest {

    @Test
    void destinationHelpersKeepBothSidesOfRelationshipInSync() {
        Travel travel = new Travel();
        Destination destination = new Destination();

        travel.addDestination(destination);

        assertEquals(1, travel.getDestinations().size());
        assertSame(travel, destination.getTravel());

        travel.removeDestination(destination);

        assertEquals(0, travel.getDestinations().size());
        assertNull(destination.getTravel());
    }
}
