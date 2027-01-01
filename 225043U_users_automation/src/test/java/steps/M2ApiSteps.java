package steps;

import io.cucumber.java.en.When;
import io.restassured.response.Response;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

/** M2 user-management API scenarios. */
public class M2ApiSteps {

    private static final String REGISTER = "/api/client/public/auth/register";
    private static final String PASSWORD = "Passw0rd1";
    private String adminToken;
    private String username;
    private String email;
    private String fullName;
    private int userId;
    private Response response;

    @When("I execute API test case {string}")
    public void execute(String testId) {
        adminToken = Data.admin();
        switch (testId) {
            case "TC-031" -> registerSuccess(false);
            case "TC-032" -> registerSuccess(true);
            case "TC-033" -> duplicateUsername();
            case "TC-034" -> duplicateEmail();
            case "TC-035" -> reservedUsername();
            case "TC-036" -> invalidUsername("abc");
            case "TC-037" -> invalidUsername(Data.unique("m2-"));
            case "TC-038" -> weakPassword();
            case "TC-039" -> mismatchedPassword();
            case "TC-041" -> listClients();
            case "TC-042" -> deactivateClient();
            case "TC-043" -> deactivateInactiveClient();
            case "TC-044" -> oldTokenAfterDeactivation();
            case "TC-045" -> deactivateAdmin();
            case "TC-165" -> ownPurchasesOnly();
            default -> throw new IllegalArgumentException("Unknown API test case: " + testId);
        }
    }

    private void registerSuccess(boolean tryAdminRole) {
        Map<String, Object> body = validRegistration();
        if (tryAdminRole) body.put("role", "ADMIN");
        response = given().baseUri(Data.BASE).contentType("application/json").body(body).post(REGISTER);

        assertEquals(201, response.statusCode(), response.asString());
        assertTrue(response.jsonPath().getBoolean("success"), response.asString());
        if (!tryAdminRole) {
            assertEquals("Registration successful. Please log in.", response.jsonPath().getString("message"));
            assertEquals("ACTIVE", response.jsonPath().getString("data.status"));
            assertNull(response.jsonPath().get("data.token"), "registration must not log the client in");
        }
        assertEquals("CLIENT", response.jsonPath().getString("data.role"), response.asString());
    }

    private void duplicateUsername() {
        createClient();
        Map<String, Object> body = validRegistration();
        body.put("username", username.toUpperCase());
        response = register(body);
        assertFieldError(409, "username", "Username is already taken");
    }

    private void duplicateEmail() {
        createClient();
        Map<String, Object> body = validRegistration();
        body.put("email", email.toUpperCase());
        response = register(body);
        assertFieldError(409, "email", "Email is already registered");
    }

    private void reservedUsername() {
        Map<String, Object> body = validRegistration();
        body.put("username", "admin");
        response = register(body);
        assertFieldError(409, "username", "Username is already taken");
    }

    private void invalidUsername(String badUsername) {
        Map<String, Object> body = validRegistration();
        body.put("username", badUsername);
        response = register(body);
        assertFieldError(400, "username", "Username " +
                (badUsername.equals("abc")
                        ? "must be between 4 and 20 characters"
                        : "can only contain letters, numbers and underscores"));
    }

    private void weakPassword() {
        Map<String, Object> body = validRegistration();
        body.put("password", "password1");
        body.put("confirmPassword", "password1");
        response = register(body);
        assertFieldError(400, "password",
                "Password must contain at least one uppercase letter, one lowercase letter and one number");
    }

    private void mismatchedPassword() {
        Map<String, Object> body = validRegistration();
        body.put("confirmPassword", "Passw0rd2");
        response = register(body);
        assertFieldError(400, "confirmPassword", "Passwords do not match");
    }

    private void listClients() {
        String activeUsername = newUsername();
        String inactiveUsername = newUsername();
        createClient(activeUsername, newEmail(), Data.unique("M2User"));
        int inactiveId = createClient(inactiveUsername, newEmail(), Data.unique("M2User"));
        deactivate(inactiveId);

        List<Response> results = new ArrayList<>();
        for (String search : List.of("m2", "M2")) {
            Response result = given().baseUri(Data.BASE)
                    .header("Authorization", "Bearer " + adminToken)
                    .queryParam("search", search)
                    .queryParam("status", "ACTIVE")
                    .queryParam("size", 100)
                    .get("/api/admin/users");
            assertEquals(200, result.statusCode(), result.asString());
            List<Map<String, ?>> users = result.jsonPath().getList("data.content");
            assertNotNull(users, result.asString());
            assertTrue(users.stream().anyMatch(u -> activeUsername.equals(u.get("username"))), result.asString());
            assertFalse(users.stream().anyMatch(u -> inactiveUsername.equals(u.get("username"))), result.asString());
            assertFalse(users.stream().anyMatch(u -> "admin".equalsIgnoreCase(String.valueOf(u.get("username")))),
                    result.asString());
            assertTrue(users.stream().allMatch(u -> "ACTIVE".equals(u.get("status"))), result.asString());
            results.add(result);
        }
    }

    private void deactivateClient() {
        createClient();
        response = deactivate(userId);
        assertEquals(200, response.statusCode(), response.asString());
        assertEquals("User deactivated successfully.", response.jsonPath().getString("message"));

        Response listed = usersByName(username);
        assertEquals(200, listed.statusCode(), listed.asString());
        assertEquals("INACTIVE", listed.jsonPath().getString("data.content[0].status"), listed.asString());
    }

    private void deactivateInactiveClient() {
        createClient();
        Response first = deactivate(userId);
        assertEquals(200, first.statusCode(), first.asString());
        response = deactivate(userId);
        assertEquals(409, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("User is already inactive", response.jsonPath().getString("message"));
    }

    private void oldTokenAfterDeactivation() {
        createClient();
        String oldToken = given().baseUri(Data.BASE).contentType("application/json")
                .body(Map.of("username", username, "password", PASSWORD))
                .post("/api/client/public/auth/login").then().statusCode(200).extract()
                .jsonPath().getString("data.token");
        Response deactivated = deactivate(userId);
        assertEquals(200, deactivated.statusCode(), deactivated.asString());

        response = given().baseUri(Data.BASE).header("Authorization", "Bearer " + oldToken)
                .get("/api/client/me");
        assertEquals(401, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("Your account is inactive. Please contact support.",
                response.jsonPath().getString("message"));
    }

    private void deactivateAdmin() {
        response = given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken)
                .patch("/api/admin/users/1/deactivate");
        assertEquals(404, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals("User not found", response.jsonPath().getString("message"));
    }

    private void ownPurchasesOnly() {
        String ownUsername = newUsername();
        String otherUsername = newUsername();
        int ownId = createClient(ownUsername, newEmail(), Data.unique("M2User"));
        createClient(otherUsername, newEmail(), Data.unique("M2User"));
        String ownToken = clientToken(ownUsername);
        String otherToken = clientToken(otherUsername);

        String ownPlantOne = Data.unique("M2Own");
        String ownPlantTwo = Data.unique("M2Own");
        String otherPlant = Data.unique("M2Other");
        int ownPlantOneId = Data.plant(adminToken, ownPlantOne, 13.0, 8);
        int ownPlantTwoId = Data.plant(adminToken, ownPlantTwo, 17.0, 8);
        int otherPlantId = Data.plant(adminToken, otherPlant, 19.0, 8);
        buy(ownToken, ownPlantOneId);
        buy(otherToken, otherPlantId);
        buy(ownToken, ownPlantTwoId);

        response = given().baseUri(Data.BASE).header("Authorization", "Bearer " + ownToken)
                .queryParam("size", 100).get("/api/client/purchases");
        assertEquals(200, response.statusCode(), response.asString());
        List<String> plantNames = response.jsonPath().getList("data.content.plantName");
        assertNotNull(plantNames, response.asString());
        assertEquals(Set.of(ownPlantOne, ownPlantTwo), Set.copyOf(plantNames), response.asString());
        assertFalse(plantNames.contains(otherPlant), response.asString());

        List<String> purchaseDates = response.jsonPath().getList("data.content.purchaseDate");
        assertNotNull(purchaseDates, response.asString());
        List<String> newestFirst = purchaseDates.stream().sorted(Comparator.reverseOrder()).toList();
        assertEquals(newestFirst, purchaseDates, "purchases are not sorted newest first");
    }

    private Map<String, Object> validRegistration() {
        return registration(newUsername(), newEmail(), Data.unique("M2User"), PASSWORD, PASSWORD);
    }

    private Map<String, Object> registration(String username, String email, String name,
                                             String password, String confirmPassword) {
        Map<String, Object> body = new HashMap<>();
        body.put("fullName", name);
        body.put("email", email);
        body.put("username", username);
        body.put("password", password);
        body.put("confirmPassword", confirmPassword);
        return body;
    }

    private Response register(Map<String, Object> body) {
        return given().baseUri(Data.BASE).contentType("application/json").body(body).post(REGISTER);
    }

    private void createClient() {
        username = newUsername();
        email = newEmail();
        fullName = Data.unique("M2User");
        userId = createClient(username, email, fullName);
    }

    private int createClient(String newUsername, String newEmail, String newFullName) {
        return Data.post(REGISTER, null,
                registration(newUsername, newEmail, newFullName, PASSWORD, PASSWORD)).getInt("data.id");
    }

    private String newUsername() { return Data.unique("m2_"); }

    private String newEmail() { return Data.unique("m2u") + "@test.com"; }

    private String clientToken(String clientUsername) {
        return given().baseUri(Data.BASE).contentType("application/json")
                .body(Map.of("username", clientUsername, "password", PASSWORD))
                .post("/api/client/public/auth/login").then().statusCode(200).extract()
                .jsonPath().getString("data.token");
    }

    private Response deactivate(int id) {
        return given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken)
                .patch("/api/admin/users/" + id + "/deactivate");
    }

    private Response usersByName(String search) {
        return given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken)
                .queryParam("search", search).queryParam("size", 100).get("/api/admin/users");
    }

    private void buy(String token, int plantId) {
        Data.post("/api/client/purchases", token, Map.of("plantId", plantId, "quantity", 1));
    }

    private void assertFieldError(int status, String field, String message) {
        assertEquals(status, response.statusCode(), response.asString());
        assertFalse(response.jsonPath().getBoolean("success"), response.asString());
        assertEquals(message, response.jsonPath().getString("errors." + field), response.asString());
    }
}
