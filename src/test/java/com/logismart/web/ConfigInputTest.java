package com.logismart.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.logismart.service.PlannerConfig;
import org.junit.Test;

/** Checks that the control values coming from the web page are validated. */
public class ConfigInputTest {

    @Test
    public void validValuesAreAccepted() {
        PlannerConfig c = WebServer.readConfig("speed=40&localHop=3&maxDays=10&priority=false&multiDrop=true&allowLarger=false");
        assertEquals(40.0, c.speedKmph, 0.0001);
        assertEquals(3.0, c.localHopKm, 0.0001);
        assertEquals(10, c.maxDays);
        assertFalse(c.usePriority);
        assertTrue(c.multiDrop);
        assertFalse(c.allowLargerVehicle);
    }

    @Test
    public void emptyQueryUsesDefaults() {
        PlannerConfig c = WebServer.readConfig(null);
        assertEquals(30.0, c.speedKmph, 0.0001);
        assertTrue(c.usePriority);
    }

    @Test
    public void textInsteadOfNumberIsRejected() {
        try {
            WebServer.readConfig("speed=fast");
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("must be a number"));
        }
    }

    @Test
    public void outOfRangeValueIsRejected() {
        try {
            WebServer.readConfig("speed=0");
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("must be between"));
        }
    }
}
