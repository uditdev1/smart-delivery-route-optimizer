package com.logismart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.logismart.model.Order;
import com.logismart.model.Priority;
import com.logismart.model.ValidationIssue;
import com.logismart.model.Vehicle;
import com.logismart.model.VehicleType;
import com.logismart.service.DataException;
import com.logismart.service.DataLoader;
import com.logismart.service.LoadResult;
import com.logismart.service.ValidationReport;
import com.logismart.service.Validator;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ValidatorAndLoaderTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private boolean anyMessageContains(ValidationReport r, String text) {
        for (ValidationIssue i : r.issues) if (i.message.contains(text)) return true;
        return false;
    }

    /** TC-04: invalid records (duplicate ID, negative weight, unknown zone, bad window) are rejected with messages. */
    @Test
    public void tc04_invalidOrdersAreRejectedWithMessages() {
        List<Order> orders = new ArrayList<Order>();
        orders.add(TestData.vanOrder("O1", "Zone A", 40, Priority.MEDIUM));
        orders.add(TestData.vanOrder("O1", "Zone A", 40, Priority.MEDIUM));                 // duplicate ID
        orders.add(TestData.vanOrder("O2", "Zone A", -5, Priority.MEDIUM));                 // negative weight
        orders.add(TestData.vanOrder("O3", "Zone Nowhere", 10, Priority.MEDIUM));           // unknown zone
        orders.add(Order.of("O4", "North Hub", "Zone A", 10, Priority.LOW, "25:99-xx",
                VehicleType.VAN, 10));                                                      // bad window
        ValidationReport r = new Validator().validate(orders, Arrays.asList(TestData.van("V1")),
                TestData.network(), null);
        assertEquals(1, r.validOrders.size());
        assertEquals(4, r.rejectedOrders);
        assertTrue(anyMessageContains(r, "Duplicate Order_ID"));
        assertTrue(anyMessageContains(r, "weight must be more than 0"));
        assertTrue(anyMessageContains(r, "not in the distance matrix"));
        assertTrue(anyMessageContains(r, "not recognised"));
    }

    /** Vehicles in maintenance are left out with an information note; bad vehicles are rejected. */
    @Test
    public void vehicleChecks() {
        List<Vehicle> vehicles = Arrays.asList(
                TestData.van("V1"),
                new Vehicle("V2", "North Hub", VehicleType.VAN, 180, 11, "Maintenance", 480),
                new Vehicle("V3", "North Hub", VehicleType.VAN, 0, 11, "Available", 480));
        ValidationReport r = new Validator().validate(new ArrayList<Order>(), vehicles, TestData.network(), null);
        assertEquals(1, r.usableVehicles.size());
        assertEquals(1, r.excludedVehicles);
        assertEquals(1, r.rejectedVehicles);
    }

    private Path write(String name, String text) throws IOException {
        File f = tmp.newFile(name);
        Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
        return f.toPath();
    }

    private static final String ORDER_HEADER =
            "Order_ID,Origin_Hub,Destination_Zone,Distance_Km,Package_Weight_Kg,Priority,Delivery_Window,"
                    + "Required_Vehicle_Type,Service_Time_Min,Existing_Planned_Distance_Km,"
                    + "Existing_Estimated_Time_Min,Delay_Min,Delivery_Status\n";

    /** TC-05: malformed values and missing IDs are rejected row by row, the good row is still loaded. */
    @Test
    public void tc05_malformedRowsAreRejectedGoodRowsLoad() throws IOException {
        Path p = write("orders.csv", ORDER_HEADER
                + "ORD-1,North Hub,Zone A,10,20,High,Flexible,Van,10,12,40,0,On Time\n"
                + "ORD-2,North Hub,Zone A,abc,20,High,Flexible,Van,10,12,40,0,On Time\n"
                + ",North Hub,Zone A,10,20,High,Flexible,Van,10,12,40,0,On Time\n"
                + "ORD-4,North Hub,Zone A,10,,Urgent,Flexible,Van,10,12,40,0,On Time\n");
        LoadResult<Order> r = DataLoader.loadOrders(p);
        assertEquals(1, r.items.size());
        assertEquals("ORD-1", r.items.get(0).id);
        assertTrue(r.issues.size() >= 4);
        boolean notNumber = false, missingId = false, badPriority = false, missingWeight = false;
        for (ValidationIssue i : r.issues) {
            if (i.message.contains("is not a number")) notNumber = true;
            if (i.message.contains("Order_ID is missing")) missingId = true;
            if (i.message.contains("is not High, Medium or Low")) badPriority = true;
            if (i.message.contains("Package_Weight_Kg is missing")) missingWeight = true;
        }
        assertTrue(notNumber && missingId && badPriority && missingWeight);
    }

    @Test
    public void missingFileGivesClearError() {
        try {
            DataLoader.loadOrders(new File(tmp.getRoot(), "does_not_exist.csv").toPath());
            fail("expected DataException");
        } catch (DataException e) {
            assertTrue(e.getMessage().contains("not found"));
        }
    }

    @Test
    public void missingColumnGivesClearError() throws IOException {
        Path p = write("bad_header.csv", "Order_ID,Origin_Hub\nORD-1,North Hub\n");
        try {
            DataLoader.loadOrders(p);
            fail("expected DataException");
        } catch (DataException e) {
            assertTrue(e.getMessage().contains("Column"));
        }
    }

    @Test
    public void emptyFileGivesClearError() throws IOException {
        Path p = write("empty.csv", "");
        try {
            DataLoader.loadVehicles(p);
            fail("expected DataException");
        } catch (DataException e) {
            assertTrue(e.getMessage().contains("empty"));
        }
    }

    @Test
    public void quotedCommaIsHandledByCsvSplitter() throws IOException {
        Path p = write("veh.csv", "Vehicle_ID,Hub,Vehicle_Type,Capacity_Kg,Cost_per_Km_INR,Availability,Max_Working_Minutes\n"
                + "V1,\"North, Hub\",Van,180,11,Available,480\n");
        LoadResult<Vehicle> r = DataLoader.loadVehicles(p);
        assertEquals(1, r.items.size());
        assertEquals("North, Hub", r.items.get(0).hub);
    }
}
