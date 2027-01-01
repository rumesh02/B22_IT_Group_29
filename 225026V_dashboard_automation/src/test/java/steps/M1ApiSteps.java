package steps;

import io.cucumber.java.en.When;
import io.restassured.response.Response;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** M1 dashboard and common API scenarios. */
public class M1ApiSteps {
    private String adminToken;

    @When("I execute API test case {string}")
    public void execute(String testId) {
        switch (testId) {
            case "TC-001" -> health();
            case "TC-002" -> adminRequiresToken();
            case "TC-003" -> clientTokenCannotAccessAdmin();
            case "TC-004" -> adminTokenCannotAccessClient();
            case "TC-005" -> clientRequiresToken();
            case "TC-006" -> invalidAdminToken();
            case "TC-007" -> invalidTokenOnPublicApi();
            case "TC-008" -> unknownUrl();
            case "TC-009" -> unsupportedMethod();
            case "TC-010" -> nonJsonBody();
            case "TC-011" -> malformedJsonBody();
            case "TC-012" -> invalidPageSize();
            case "TC-013" -> invalidSortBy();
            case "TC-014" -> invalidSortDir();
            case "TC-015" -> dashboardCountsMatchLists();
            default -> throw new IllegalArgumentException("Unknown API test case: " + testId);
        }
    }

    private void health() {
        Response response = Data.request(null).get("/api/health");
        assertEquals(200, response.statusCode(), response.asString());
        assertTrue(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("Application is running", response.jsonPath().getString("message"));
        assertEquals("UP", response.jsonPath().getString("data.status"));
        assertEquals("UP", response.jsonPath().getString("data.database"));
    }

    private void adminRequiresToken() {
        assertError(Data.request(null).get("/api/admin/dashboard/summary"),
                401, "Authentication required");
    }

    private void clientTokenCannotAccessAdmin() {
        String token = Data.token("/api/client/public/auth/login", "user", "User@123");
        assertError(Data.request(token).get("/api/admin/dashboard/summary"),
                403, "You do not have permission to access this resource");
    }

    private void adminTokenCannotAccessClient() {
        assertError(Data.request(admin()).get("/api/client/purchases"),
                403, "You do not have permission to access this resource");
    }

    private void clientRequiresToken() {
        assertError(Data.request(null).get("/api/client/purchases"),
                401, "Authentication required");
    }

    private void invalidAdminToken() {
        assertError(Data.request("invalid.token.value").get("/api/admin/dashboard/summary"),
                401, "Invalid or expired token");
    }

    private void invalidTokenOnPublicApi() {
        Response response = Data.request("invalid.token.value").get("/api/client/public/plants");
        assertEquals(200, response.statusCode(), response.asString());
        assertTrue(response.jsonPath().getBoolean("success"), response.asString());
    }

    private void unknownUrl() {
        assertError(Data.request(admin()).get("/api/admin/unknown-resource"),
                404, "Resource not found");
    }

    private void unsupportedMethod() {
        assertError(Data.request(admin()).delete("/api/admin/dashboard/summary"),
                405, "Method DELETE is not supported for this endpoint");
    }

    private void nonJsonBody() {
        Response response = Data.request(admin()).header("Content-Type", "text/plain")
                .body("name=Test").post("/api/admin/categories");
        assertError(response, 415, "Content-Type must be application/json");
    }

    private void malformedJsonBody() {
        Response response = Data.request(admin()).contentType("application/json")
                .body("{\"name\":\"Test\"").post("/api/admin/categories");
        assertEquals(400, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("Malformed request body", response.jsonPath().getString("message"));
    }

    private void invalidPageSize() {
        Response response = Data.request(admin()).queryParam("size", 101).get("/api/admin/users");
        assertError(response, 400, "Size must be between 1 and 100");
    }

    private void invalidSortBy() {
        Response response = Data.request(admin()).queryParam("sortBy", "abc").get("/api/admin/sales");
        assertEquals(400, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertTrue(response.jsonPath().getString("message").startsWith("Invalid sortBy value. Allowed:"),
                response.asString());
    }

    private void invalidSortDir() {
        Response response = Data.request(admin()).queryParam("sortDir", "up").get("/api/admin/categories");
        assertError(response, 400, "Invalid sortDir value. Allowed: asc, desc");
    }

    private void dashboardCountsMatchLists() {
        Response summaryResponse = Data.request(admin()).get("/api/admin/dashboard/summary");
        assertEquals(200, summaryResponse.statusCode(), summaryResponse.asString());
        var summary = summaryResponse.jsonPath();

        List<Map<String, ?>> categories = Data.allRows("/api/admin/categories", admin());
        List<Map<String, ?>> plants = Data.allRows("/api/admin/plants", admin());
        List<Map<String, ?>> sales = Data.allRows("/api/admin/sales", admin());
        List<Map<String, ?>> users = Data.allRows("/api/admin/users", admin());

        long mainCategories = categories.stream().filter(row -> row.get("parentId") == null).count();
        long subCategories = categories.size() - mainCategories;
        long lowStock = plants.stream()
                .filter(row -> ((Number) row.get("quantity")).intValue() < 5).count();
        double revenue = sales.stream()
                .mapToDouble(row -> ((Number) row.get("totalPrice")).doubleValue()).sum();
        long activeUsers = users.stream().filter(row -> "ACTIVE".equals(row.get("status"))).count();
        long inactiveUsers = users.stream().filter(row -> "INACTIVE".equals(row.get("status"))).count();

        assertEquals(mainCategories, summary.getLong("data.categories.mainCategories"), summaryResponse.asString());
        assertEquals(subCategories, summary.getLong("data.categories.subCategories"), summaryResponse.asString());
        assertEquals(Data.totalElements("/api/admin/plants", admin()),
                summary.getLong("data.plants.total"), summaryResponse.asString());
        assertEquals(lowStock, summary.getLong("data.plants.lowStock"), summaryResponse.asString());
        assertEquals(sales.size(), summary.getLong("data.sales.total"), summaryResponse.asString());
        assertEquals(revenue, summary.getDouble("data.sales.revenue"), 0.01, summaryResponse.asString());
        assertEquals(users.size(), summary.getLong("data.users.total"), summaryResponse.asString());
        assertEquals(activeUsers, summary.getLong("data.users.active"), summaryResponse.asString());
        assertEquals(inactiveUsers, summary.getLong("data.users.inactive"), summaryResponse.asString());
    }

    private String admin() {
        if (adminToken == null) adminToken = Data.admin();
        return adminToken;
    }

    private void assertError(Response response, int status, String message) {
        assertEquals(status, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals(message, response.jsonPath().getString("message"), response.asString());
    }
}
