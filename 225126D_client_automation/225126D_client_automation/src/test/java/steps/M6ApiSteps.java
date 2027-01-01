package steps;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import io.cucumber.java.en.When;
import io.restassured.response.Response;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

/** M6 client catalog and purchase API scenarios. */
public class M6ApiSteps {

    private static final String REGISTER = "/api/client/public/auth/register";
    private static final String PASSWORD = "Passw0rd1";
    private String adminToken;

    @When("I execute API test case {string}")
    public void execute(String testId) {
        switch (testId) {
            case "TC-040" -> invalidEmail();
            case "TC-137" -> deleteClientPurchase();
            case "TC-154" -> catalogPaging();
            case "TC-155" -> stockVisibility();
            case "TC-156" -> categorySearch();
            case "TC-157" -> invalidPage();
            case "TC-158" -> missingPlant();
            case "TC-160" -> purchaseAboveStock();
            case "TC-161" -> purchaseOutOfStock();
            case "TC-162" -> purchaseZeroQuantity();
            case "TC-163" -> guestPurchase();
            case "TC-164" -> buyInfo();
            case "TC-166" -> purchasesByTotalPrice();
            case "TC-167" -> purchasePriceIsSnapshot();
            case "TC-168" -> accountDetails();
            default -> throw new IllegalArgumentException("Unknown API test case: " + testId);
        }
    }

    private void invalidEmail() {
        Map<String, Object> body = registration(newIdentity());
        body.put("email", "john@domain");
        Response response = given().baseUri(Data.BASE).contentType("application/json")
                .body(body).post(REGISTER);
        assertEquals(400, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("Please enter a valid email address",
                response.jsonPath().getString("errors.email"), response.asString());
    }

    private void deleteClientPurchase() {
        String admin = adminToken();
        String token = clientToken();
        Category category = newCategory();
        Plant plant = createPlant(Data.unique("M6Delete"), 12.5, 10, category.subId());
        Integer saleId = null;
        boolean saleDeleted = false;

        try {
            Response purchased = purchase(token, plant.id(), 2);
            assertEquals(201, purchased.statusCode(), purchased.asString());
            assertTrue(purchased.jsonPath().getBoolean("success"), purchased.asString());
            saleId = purchased.jsonPath().getInt("data.id");
            assertEquals(plant.id(), purchased.jsonPath().getInt("data.plantId"), purchased.asString());
            assertEquals(2, purchased.jsonPath().getInt("data.quantity"), purchased.asString());

            Response deleted = given().baseUri(Data.BASE).header("Authorization", "Bearer " + admin)
                    .delete("/api/admin/sales/" + saleId);
            assertEquals(200, deleted.statusCode(), deleted.asString());
            assertTrue(deleted.jsonPath().getBoolean("success"), deleted.asString());
            assertEquals("Sale deleted successfully", deleted.jsonPath().getString("message"));
            saleDeleted = true;

            Response after = clientPurchases(token);
            assertEquals(200, after.statusCode(), after.asString());
            int deletedSaleId = saleId;
            boolean purchaseStillExists = purchaseRows(after).stream()
                    .anyMatch(row -> ((Number) row.get("id")).intValue() == deletedSaleId);
            assertFalse(purchaseStillExists, "deleted purchase is still listed");
        } finally {
            cleanupPurchaseTestData(admin, plant, category, saleId, saleDeleted);
        }
    }

    private void cleanupPurchaseTestData(String admin, Plant plant, Category category,
                                         Integer saleId, boolean saleDeleted) {
        if (saleId != null && !saleDeleted) {
            Response deleted = given().baseUri(Data.BASE).header("Authorization", "Bearer " + admin)
                    .delete("/api/admin/sales/" + saleId);
            assertTrue(deleted.statusCode() == 200 || deleted.statusCode() == 404, deleted.asString());
        }

        Response plantDeleted = given().baseUri(Data.BASE).header("Authorization", "Bearer " + admin)
                .delete("/api/admin/plants/" + plant.id());
        assertEquals(200, plantDeleted.statusCode(), plantDeleted.asString());

        Response subCategoryDeleted = given().baseUri(Data.BASE).header("Authorization", "Bearer " + admin)
                .delete("/api/admin/categories/" + category.subId());
        assertEquals(200, subCategoryDeleted.statusCode(), subCategoryDeleted.asString());

        Response mainCategoryDeleted = given().baseUri(Data.BASE).header("Authorization", "Bearer " + admin)
                .delete("/api/admin/categories/" + category.mainId());
        assertEquals(200, mainCategoryDeleted.statusCode(), mainCategoryDeleted.asString());
    }

    private void catalogPaging() {
        int subId = newCategory().subId();
        String marker = Data.unique("M6Page");
        for (int i = 0; i < 13; i++) {
            createPlant(marker + "P" + i, 10.25 + i, 10, subId);
        }

        Response first = given().baseUri(Data.BASE).get("/api/client/public/plants");
        assertEquals(200, first.statusCode(), first.asString());
        assertTrue(first.jsonPath().getBoolean("success"), first.asString());
        assertEquals(12, first.jsonPath().getInt("data.size"), first.asString());
        List<String> firstNames = first.jsonPath().getList("data.content.name");
        assertEquals(12, firstNames.size(), first.asString());
        List<String> sorted = firstNames.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        assertEquals(sorted, firstNames, "default catalog sort should be name ascending");
        List<String> prices = rawPriceValues(first.asString());
        assertEquals(12, prices.size(), first.asString());
        assertTrue(prices.stream().allMatch(price -> price.matches("\\d+\\.\\d{2}")),
                prices.toString());

        Response second = given().baseUri(Data.BASE).queryParam("page", 2)
                .get("/api/client/public/plants");
        assertEquals(200, second.statusCode(), second.asString());
        assertFalse(second.jsonPath().getList("data.content").isEmpty(), second.asString());
    }

    private void stockVisibility() {
        String marker = Data.unique("M6Stock");
        int subId = newCategory().subId();
        Plant zero = createPlant(marker + "Zero", 8, 0, subId);
        Plant few = createPlant(marker + "Few", 8, 3, subId);
        Plant available = createPlant(marker + "Fern", 8, 10, subId);

        Response response = given().baseUri(Data.BASE).queryParam("search", marker)
                .get("/api/client/public/plants");
        assertEquals(200, response.statusCode(), response.asString());
        List<Map<String, ?>> plants = response.jsonPath().getList("data.content");
        assertEquals(3, plants.size(), response.asString());

        Map<String, ?> zeroData = plantByName(plants, zero.name());
        assertEquals("OUT_OF_STOCK", zeroData.get("stockStatus"));
        assertEquals("Out of Stock", zeroData.get("stockLabel"));
        assertEquals(Boolean.FALSE, zeroData.get("canBuy"));
        assertNull(zeroData.get("availableQuantity"), "zero stock quantity should not be exposed");

        Map<String, ?> fewData = plantByName(plants, few.name());
        assertEquals("LOW_STOCK", fewData.get("stockStatus"));
        assertEquals("Only 3 left", fewData.get("stockLabel"));
        assertEquals(3, ((Number) fewData.get("availableQuantity")).intValue());

        Map<String, ?> availableData = plantByName(plants, available.name());
        assertEquals("IN_STOCK", availableData.get("stockStatus"));
        assertEquals("In Stock", availableData.get("stockLabel"));
        assertNull(availableData.get("availableQuantity"), "normal stock quantity should not be exposed");
    }

    private void categorySearch() {
        Category category = newCategory();
        int otherSubId = newCategory().subId();
        String marker = Data.unique("FernM6");
        Plant matching = createPlant(marker + "In", 12.5, 10, category.subId());
        Plant outside = createPlant(marker + "Out", 13, 10, otherSubId);

        Response response = given().baseUri(Data.BASE).queryParam("search", marker.toLowerCase())
                .queryParam("categoryId", category.mainId())
                .get("/api/client/public/plants");
        assertEquals(200, response.statusCode(), response.asString());
        List<String> results = response.jsonPath().getList("data.content.name");
        assertEquals(List.of(matching.name()), results, response.asString());
        assertFalse(results.contains(outside.name()), response.asString());
    }

    private void invalidPage() {
        Response response = given().baseUri(Data.BASE).queryParam("page", 0)
                .get("/api/client/public/plants");
        assertEquals(400, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("Page must be 1 or greater", response.jsonPath().getString("message"));
    }

    private void missingPlant() {
        Response response = given().baseUri(Data.BASE).get("/api/client/public/plants/999999");
        assertEquals(404, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("Plant not found", response.jsonPath().getString("message"));
    }

    private void purchaseAboveStock() {
        Plant plant = createPlant(Data.unique("M6Few"), 12.5, 3, newCategory().subId());
        Response response = purchase(clientToken(), plant.id(), 4);
        assertEquals(400, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("Validation failed", response.jsonPath().getString("message"));
        assertEquals("Only 3 items available in stock",
                response.jsonPath().getString("errors.quantity"), response.asString());
        assertEquals(3, plantQuantity(plant.id()), "rejected purchase changed stock");
    }

    private void purchaseOutOfStock() {
        Plant plant = createPlant(Data.unique("M6Zero"), 12.5, 0, newCategory().subId());
        Response response = purchase(clientToken(), plant.id(), 1);
        assertEquals(409, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("This plant is out of stock", response.jsonPath().getString("message"));
    }

    private void purchaseZeroQuantity() {
        Plant plant = createPlant(Data.unique("M6Fern"), 12.5, 10, newCategory().subId());
        Response response = purchase(clientToken(), plant.id(), 0);
        assertEquals(400, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("Quantity must be greater than 0",
                response.jsonPath().getString("errors.quantity"), response.asString());
    }

    private void guestPurchase() {
        Plant plant = createPlant(Data.unique("M6Guest"), 12.5, 10, newCategory().subId());
        Response response = purchase(null, plant.id(), 1);
        assertEquals(401, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("Authentication required", response.jsonPath().getString("message"));
        assertEquals(10, plantQuantity(plant.id()), "guest purchase changed stock");

        Response purchases = clientPurchases(clientToken());
        assertEquals(200, purchases.statusCode(), purchases.asString());
        assertTrue(purchaseRows(purchases).stream()
                .noneMatch(row -> plant.name().equals(row.get("plantName"))), purchases.asString());
    }

    private void buyInfo() {
        Plant plant = createPlant(Data.unique("M6Fern"), 12.5, 10, newCategory().subId());
        Response response = given().baseUri(Data.BASE)
                .header("Authorization", "Bearer " + clientToken())
                .get("/api/client/plants/" + plant.id() + "/buy-info");
        assertEquals(200, response.statusCode(), response.asString());
        assertTrue(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals(plant.name(), response.jsonPath().getString("data.plantName"));
        assertEquals(12.5, response.jsonPath().getDouble("data.unitPrice"), 0.001);
        assertEquals(10, response.jsonPath().getInt("data.availableStock"));
    }

    private void purchasesByTotalPrice() {
        String token = clientToken();
        Plant cheaper = createPlant(Data.unique("M6Low"), 10, 10, newCategory().subId());
        Plant dearer = createPlant(Data.unique("M6High"), 30, 10, newCategory().subId());
        buy(token, cheaper.id(), 1);
        buy(token, dearer.id(), 2);

        Response response = given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                .queryParam("size", 100).queryParam("sortBy", "totalPrice").queryParam("sortDir", "desc")
                .get("/api/client/purchases");
        assertEquals(200, response.statusCode(), response.asString());
        List<Double> totals = response.jsonPath().getList("data.content.totalPrice", Double.class);
        assertTrue(totals.size() >= 2, response.asString());
        List<Double> descending = totals.stream().sorted(Comparator.reverseOrder()).toList();
        assertEquals(descending, totals, "purchases are not sorted by total price descending");
        Set<String> createdPlantNames = Set.of(cheaper.name(), dearer.name());
        List<Map<String, ?>> allPurchases = response.jsonPath().getList("data.content");
        List<Map<String, ?>> createdPurchases = allPurchases.stream()
                .filter(row -> createdPlantNames.contains(row.get("plantName")))
                .toList();
        assertEquals(2, createdPurchases.size(), response.asString());
        assertEquals(dearer.name(), createdPurchases.get(0).get("plantName"));
        assertEquals(cheaper.name(), createdPurchases.get(1).get("plantName"));
    }

    private void purchasePriceIsSnapshot() {
        String token = clientToken();
        Category category = newCategory();
        Plant plant = createPlant(Data.unique("M6Snapshot"), 12.5, 10, category.subId());
        buy(token, plant.id(), 2);
        updatePlant(plant, 20.0);

        Response response = clientPurchases(token);
        assertEquals(200, response.statusCode(), response.asString());
        List<Map<String, ?>> rows = purchaseRows(response);
        Map<String, ?> purchase = rows.stream()
                .filter(row -> plant.name().equals(row.get("plantName"))).findFirst().orElseThrow();
        assertEquals(12.5, ((Number) purchase.get("unitPrice")).doubleValue(), 0.001);
        assertEquals(25.0, ((Number) purchase.get("totalPrice")).doubleValue(), 0.001);
    }

    private void accountDetails() {
        Identity owner = new Identity("Test Client", "user@qatraining.local", "user");
        Identity other = newIdentity();
        createClient(other);

        Response response = given().baseUri(Data.BASE)
                .header("Authorization", "Bearer " + clientToken())
                .get("/api/client/me");
        assertEquals(200, response.statusCode(), response.asString());
        assertTrue(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals(owner.username(), response.jsonPath().getString("data.username"));
        assertEquals("CLIENT", response.jsonPath().getString("data.role"));
        assertEquals("ACTIVE", response.jsonPath().getString("data.status"));
        assertFalse(response.asString().contains(other.username()), response.asString());
    }

    private String adminToken() {
        if (adminToken == null) adminToken = Data.admin();
        return adminToken;
    }

    private Category newCategory() {
        String token = adminToken();
        int mainId = Data.post("/api/admin/categories", token,
                Map.of("name", Data.unique("M6"))).getInt("data.id");
        int subId = Data.post("/api/admin/categories", token,
                Map.of("name", Data.unique("S6"), "parentId", mainId)).getInt("data.id");
        return new Category(mainId, subId);
    }

    private Plant createPlant(String name, double price, int quantity, int subCategoryId) {
        int id = Data.post("/api/admin/plants", adminToken(), Map.of(
                "name", name,
                "price", price,
                "quantity", quantity,
                "categoryId", subCategoryId)).getInt("data.id");
        return new Plant(id, name);
    }

    private int plantQuantity(int id) {
        Response response = given().baseUri(Data.BASE)
                .header("Authorization", "Bearer " + adminToken())
                .get("/api/admin/plants/" + id);
        assertEquals(200, response.statusCode(), response.asString());
        return response.jsonPath().getInt("data.quantity");
    }

    private void updatePlant(Plant plant, double price) {
        Response details = given().baseUri(Data.BASE)
                .header("Authorization", "Bearer " + adminToken())
                .get("/api/admin/plants/" + plant.id());
        assertEquals(200, details.statusCode(), details.asString());
        int categoryId = details.jsonPath().getInt("data.categoryId");
        Response updated = given().baseUri(Data.BASE)
                .header("Authorization", "Bearer " + adminToken())
                .contentType("application/json")
                .body(Map.of("name", plant.name(), "price", price,
                        "quantity", details.jsonPath().getInt("data.quantity"),
                        "categoryId", categoryId))
                .put("/api/admin/plants/" + plant.id());
        assertEquals(200, updated.statusCode(), updated.asString());
    }

    private Identity newIdentity() {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        return new Identity("M6User" + suffix.substring(0, 8),
                "m6u" + suffix + "@test.com", "m6_" + suffix.substring(0, 12));
    }

    private List<String> rawPriceValues(String json) {
        List<String> prices = new ArrayList<>();
        try (JsonParser parser = new JsonFactory().createParser(json)) {
            while (parser.nextToken() != null) {
                if (parser.currentToken() == JsonToken.FIELD_NAME
                        && "price".equals(parser.currentName())) {
                    JsonToken valueToken = parser.nextToken();
                    if (valueToken == null || !valueToken.isNumeric()) {
                        throw new AssertionError("Catalog price was not a JSON number");
                    }
                    prices.add(parser.getText());
                }
            }
        } catch (IOException e) {
            throw new AssertionError("Could not parse catalog response JSON", e);
        }
        return prices;
    }

    private Map<String, Object> registration(Identity identity) {
        Map<String, Object> body = new HashMap<>();
        body.put("fullName", identity.fullName());
        body.put("email", identity.email());
        body.put("username", identity.username());
        body.put("password", PASSWORD);
        body.put("confirmPassword", PASSWORD);
        return body;
    }

    private void createClient(Identity identity) {
        Data.post(REGISTER, null, registration(identity));
    }

    private String clientToken() {
        return Data.client();
    }

    private Response purchase(String token, int plantId, int quantity) {
        var request = given().baseUri(Data.BASE).contentType("application/json")
                .body(Map.of("plantId", plantId, "quantity", quantity));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return request.post("/api/client/purchases");
    }

    private void buy(String token, int plantId, int quantity) {
        Data.post("/api/client/purchases", token, Map.of("plantId", plantId, "quantity", quantity));
    }

    private Response clientPurchases(String token) {
        return given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                .queryParam("size", 100).get("/api/client/purchases");
    }

    private List<Map<String, ?>> purchaseRows(Response response) {
        List<Map<String, ?>> rows = response.jsonPath().getList("data.content");
        return rows == null ? new ArrayList<>() : rows;
    }

    private Map<String, ?> plantByName(List<Map<String, ?>> plants, String name) {
        return plants.stream().filter(plant -> name.equals(plant.get("name"))).findFirst().orElseThrow();
    }

    private record Identity(String fullName, String email, String username) { }
    private record Category(int mainId, int subId) { }
    private record Plant(int id, String name) { }
}
