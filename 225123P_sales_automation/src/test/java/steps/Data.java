package steps;

import io.restassured.RestAssured;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Test data and API helpers shared by M5 scenarios. */
final class Data {
    static final String BASE = System.getProperty("baseUrl", "http://localhost:8080");

    private Data() { }

    static String unique(String prefix) {
        return prefix + ThreadLocalRandom.current().nextInt(10000, 99999);
    }

    static String admin() {
        return token("/api/admin/auth/login", "admin", "Admin@123");
    }

    static String client() {
        return token("/api/client/public/auth/login", "user", "User@123");
    }

    static String token(String path, String username, String password) {
        return post(path, null, Map.of("username", username, "password", password)).getString("data.token");
    }

    static JsonPath post(String path, String token, Object body) {
        var request = RestAssured.given().baseUri(BASE).contentType("application/json").body(body);
        if (token != null) request.header("Authorization", "Bearer " + token);
        Response response = request.post(path);
        if (response.statusCode() >= 300) {
            throw new AssertionError("POST " + path + " -> " + response.statusCode() + " " + response.asString());
        }
        return response.jsonPath();
    }

    static Category category(String token) {
        int mainId = post("/api/admin/categories", token,
                Map.of("name", unique("M5M"))).getInt("data.id");
        int subId = post("/api/admin/categories", token,
                Map.of("name", unique("M5S"), "parentId", mainId)).getInt("data.id");
        return new Category(mainId, subId);
    }

    static Plant plant(String token, String name, double price, int quantity) {
        int categoryId = category(token).subId();
        int id = post("/api/admin/plants", token, Map.of(
                "name", name, "price", price, "quantity", quantity, "categoryId", categoryId))
                .getInt("data.id");
        return new Plant(id, name, categoryId);
    }

    /** The default Client account. Newly registered Clients cannot log in (BUG-001). */
    static Identity existingClient() {
        return new Identity("user");
    }

    static int quantity(String token, int plantId) {
        Response response = RestAssured.given().baseUri(BASE)
                .header("Authorization", "Bearer " + token)
                .get("/api/admin/plants/" + plantId);
        if (response.statusCode() != 200) {
            throw new AssertionError("GET plant -> " + response.statusCode() + " " + response.asString());
        }
        return response.jsonPath().getInt("data.quantity");
    }

    record Category(int mainId, int subId) { }
    record Plant(int id, String name, int categoryId) { }
    record Identity(String username) { }
}
