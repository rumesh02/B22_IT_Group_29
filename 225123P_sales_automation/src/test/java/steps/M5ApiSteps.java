package steps;

import io.cucumber.java.en.When;
import io.restassured.response.Response;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

/** M5 sales API scenarios. */
public class M5ApiSteps {
    private String adminToken;

    @When("I execute API test case {string}")
    public void execute(String testId) {
        adminToken = Data.admin();
        switch (testId) {
            case "TC-124" -> validSale();
            case "TC-125" -> missingPlant();
            case "TC-126" -> quantityZero();
            case "TC-127" -> decimalQuantity();
            case "TC-128" -> quantityAboveStock();
            case "TC-129" -> outOfStock();
            case "TC-130" -> unknownPlant();
            case "TC-131" -> listCustomerTypesNewestFirst();
            case "TC-132" -> customerTypeAndSearch();
            case "TC-133" -> invalidDateRange();
            case "TC-134" -> salePriceSnapshot();
            case "TC-135" -> deleteRestoresStock();
            case "TC-136" -> deleteUnknownSale();
            case "TC-138" -> searchPlantName();
            case "TC-159" -> clientPurchaseCreatesSale();
            default -> throw new IllegalArgumentException("Unknown API test case: " + testId);
        }
    }

    private void validSale() {
        Data.Plant plant = Data.plant(adminToken, Data.unique("M5Sale"), 10, 10);
        Response response = createSale(plant.id(), 3);
        assertEquals(201, response.statusCode(), response.asString());
        assertTrue(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("Admin", response.jsonPath().getString("data.customer"));
        assertEquals("ADMIN", response.jsonPath().getString("data.customerType"));
        assertEquals(3, response.jsonPath().getInt("data.quantity"));
        assertEquals(10.0, response.jsonPath().getDouble("data.unitPrice"), 0.001);
        assertEquals(30.0, response.jsonPath().getDouble("data.totalPrice"), 0.001);
        assertEquals(7, Data.quantity(adminToken, plant.id()));
    }

    private void missingPlant() {
        Response response = createSaleBody(Map.of("quantity", 1));
        assertFieldError(response, 400, "plantId", "Plant is required");
    }

    private void quantityZero() {
        Data.Plant plant = Data.plant(adminToken, Data.unique("M5Zero"), 10, 10);
        assertFieldError(createSale(plant.id(), 0), 400, "quantity", "Quantity must be greater than 0");
        assertEquals(10, Data.quantity(adminToken, plant.id()));
    }

    private void decimalQuantity() {
        Data.Plant plant = Data.plant(adminToken, Data.unique("M5Decimal"), 10, 10);
        Response response = createSaleBody(Map.of("plantId", plant.id(), "quantity", 1.5));
        assertFieldError(response, 400, "quantity", "Quantity must be a whole number");
        assertEquals(10, Data.quantity(adminToken, plant.id()));
    }

    private void quantityAboveStock() {
        Data.Plant plant = Data.plant(adminToken, Data.unique("M5Few"), 10, 7);
        Response response = createSale(plant.id(), 8);
        assertFieldError(response, 400, "quantity", "Only 7 items available in stock");
        assertEquals(7, Data.quantity(adminToken, plant.id()));
    }

    private void outOfStock() {
        Data.Plant plant = Data.plant(adminToken, Data.unique("M5Empty"), 10, 0);
        Response response = createSale(plant.id(), 1);
        assertEquals(409, response.statusCode(), response.asString());
        assertEquals("This plant is out of stock", response.jsonPath().getString("message"));
        assertEquals(0, Data.quantity(adminToken, plant.id()));
    }

    private void unknownPlant() {
        Response response = createSale(999999, 1);
        assertFieldError(response, 400, "plantId", "Plant not found");
    }

    private void listCustomerTypesNewestFirst() {
        Data.Plant adminPlant = Data.plant(adminToken, Data.unique("M5Admin"), 10, 10);
        createSale(adminPlant.id(), 1).then().statusCode(201);

        Data.Identity client = Data.existingClient();
        Data.Plant clientPlant = Data.plant(adminToken, Data.unique("M5Client"), 12, 10);
        Data.post("/api/client/purchases", Data.client(),
                Map.of("plantId", clientPlant.id(), "quantity", 1));

        Response response = sales(Map.of("size", 100));
        assertEquals(200, response.statusCode(), response.asString());
        List<Map<String, ?>> rows = response.jsonPath().getList("data.content");
        assertNotNull(rows, response.asString());
        assertTrue(rows.stream().anyMatch(row -> "ADMIN".equals(row.get("customerType"))), response.asString());
        assertTrue(rows.stream().anyMatch(row -> "CLIENT".equals(row.get("customerType"))
                && client.username().equals(row.get("customer"))), response.asString());
        List<String> dates = rows.stream().map(row -> String.valueOf(row.get("soldDate"))).toList();
        assertEquals(dates.stream().sorted(Comparator.reverseOrder()).toList(), dates,
                "sales should be ordered newest first");
    }

    private void customerTypeAndSearch() {
        Data.Plant adminPlant = Data.plant(adminToken, Data.unique("M5SearchAdmin"), 10, 10);
        createSale(adminPlant.id(), 1).then().statusCode(201);

        Data.Identity client = Data.existingClient();
        Data.Plant clientPlant = Data.plant(adminToken, Data.unique("M5SearchClient"), 12, 10);
        Data.post("/api/client/purchases", Data.client(),
                Map.of("plantId", clientPlant.id(), "quantity", 1));

        Response admin = sales(Map.of("customerType", "ADMIN", "search", "ADMIN", "size", 100));
        assertEquals(200, admin.statusCode(), admin.asString());
        List<Map<String, ?>> adminRows = admin.jsonPath().getList("data.content");
        assertFalse(adminRows.isEmpty(), admin.asString());
        assertTrue(adminRows.stream().allMatch(row -> "ADMIN".equals(row.get("customerType"))), admin.asString());

        Response clients = sales(Map.of("customerType", "CLIENT", "search", client.username(), "size", 100));
        assertEquals(200, clients.statusCode(), clients.asString());
        List<Map<String, ?>> clientRows = clients.jsonPath().getList("data.content");
        assertFalse(clientRows.isEmpty(), clients.asString());
        assertTrue(clientRows.stream().allMatch(row -> "CLIENT".equals(row.get("customerType"))
                && client.username().equals(row.get("customer"))), clients.asString());
    }

    private void invalidDateRange() {
        Response response = sales(Map.of("soldFrom", "2026-11-20", "soldTo", "2026-11-10"));
        assertEquals(400, response.statusCode(), response.asString());
        assertEquals("soldFrom must be on or before soldTo", response.jsonPath().getString("message"));
    }

    private void salePriceSnapshot() {
        Data.Plant plant = Data.plant(adminToken, Data.unique("M5Snapshot"), 10, 10);
        Response created = createSale(plant.id(), 3);
        assertEquals(201, created.statusCode(), created.asString());
        int saleId = created.jsonPath().getInt("data.id");

        Response update = given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken)
                .contentType("application/json")
                .body(Map.of("name", plant.name(), "price", 25.0, "quantity", 7, "categoryId", plant.categoryId()))
                .put("/api/admin/plants/" + plant.id());
        assertEquals(200, update.statusCode(), update.asString());

        Response earlier = sales(Map.of("search", plant.name(), "size", 100));
        assertEquals(200, earlier.statusCode(), earlier.asString());
        Map<String, ?> row = rows(earlier).stream()
                .filter(item -> ((Number) item.get("id")).intValue() == saleId)
                .findFirst().orElseThrow();
        assertEquals(10.0, ((Number) row.get("unitPrice")).doubleValue(), 0.001);
        assertEquals(30.0, ((Number) row.get("totalPrice")).doubleValue(), 0.001);

        Response later = createSale(plant.id(), 1);
        assertEquals(201, later.statusCode(), later.asString());
        assertEquals(25.0, later.jsonPath().getDouble("data.unitPrice"), 0.001);
    }

    private void deleteRestoresStock() {
        Data.Plant plant = Data.plant(adminToken, Data.unique("M5Delete"), 10, 10);
        Response created = createSale(plant.id(), 3);
        assertEquals(201, created.statusCode(), created.asString());
        int saleId = created.jsonPath().getInt("data.id");
        assertEquals(7, Data.quantity(adminToken, plant.id()));

        Response deleted = given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken)
                .delete("/api/admin/sales/" + saleId);
        assertEquals(200, deleted.statusCode(), deleted.asString());
        assertEquals("Sale deleted successfully", deleted.jsonPath().getString("message"));
        assertEquals(10, Data.quantity(adminToken, plant.id()));
    }

    private void deleteUnknownSale() {
        Response response = given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken)
                .delete("/api/admin/sales/999999");
        assertEquals(404, response.statusCode(), response.asString());
        assertEquals("Sale not found", response.jsonPath().getString("message"));
    }

    private void searchPlantName() {
        String marker = Data.unique("M5Search");
        Data.Plant plant = Data.plant(adminToken, marker + "Plant", 10, 10);
        createSale(plant.id(), 1).then().statusCode(201);
        for (String search : List.of(marker.toLowerCase(), marker.toUpperCase())) {
            Response response = sales(Map.of("search", search, "size", 100));
            assertEquals(200, response.statusCode(), response.asString());
            List<String> names = rows(response).stream().map(row -> String.valueOf(row.get("plantName"))).toList();
            assertTrue(names.contains(plant.name()), response.asString());
        }
    }

    private void clientPurchaseCreatesSale() {
        Data.Identity client = Data.existingClient();
        Data.Plant plant = Data.plant(adminToken, Data.unique("M5Purchase"), 12.5, 10);
        Response purchase = given().baseUri(Data.BASE).contentType("application/json")
                .header("Authorization", "Bearer " + Data.client())
                .body(Map.of("plantId", plant.id(), "quantity", 2))
                .post("/api/client/purchases");
        assertEquals(201, purchase.statusCode(), purchase.asString());
        assertEquals(12.5, purchase.jsonPath().getDouble("data.unitPrice"), 0.001);
        assertEquals(25.0, purchase.jsonPath().getDouble("data.totalPrice"), 0.001);
        assertEquals(8, Data.quantity(adminToken, plant.id()), "Client purchase did not reduce stock");

        Response response = sales(Map.of("search", plant.name(), "size", 100));
        assertEquals(200, response.statusCode(), response.asString());
        Map<String, ?> sale = rows(response).stream().filter(row -> plant.name().equals(row.get("plantName")))
                .findFirst().orElseThrow();
        assertEquals("CLIENT", sale.get("customerType"));
        assertEquals(client.username(), sale.get("customer"));
    }

    private Response createSale(int plantId, int quantity) {
        return createSaleBody(Map.of("plantId", plantId, "quantity", quantity));
    }

    private Response createSaleBody(Map<String, ?> body) {
        return given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken)
                .contentType("application/json").body(body).post("/api/admin/sales");
    }

    private Response sales(Map<String, ?> query) {
        var request = given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken);
        query.forEach((name, value) -> request.queryParam(name, value));
        return request.get("/api/admin/sales");
    }

    private List<Map<String, ?>> rows(Response response) {
        List<Map<String, ?>> result = response.jsonPath().getList("data.content");
        return result == null ? List.of() : result;
    }

    private void assertFieldError(Response response, int status, String field, String message) {
        assertEquals(status, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals(message, response.jsonPath().getString("errors." + field), response.asString());
    }
}
