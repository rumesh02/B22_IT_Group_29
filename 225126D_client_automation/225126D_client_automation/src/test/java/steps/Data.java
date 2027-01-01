package steps;

import io.restassured.RestAssured;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;

import java.util.Map;
import java.util.UUID;

/** Creates the test data a UI test needs, through the API (Rest Assured). */
final class Data {
    static final String BASE = System.getProperty("baseUrl", "http://localhost:8080");

    static String unique(String prefix) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return prefix + suffix;
    }

    static String token(String path, String user, String password) {
        return post(path, null, Map.of("username", user, "password", password)).getString("data.token");
    }

    static String admin() { return token("/api/admin/auth/login", "admin", "Admin@123"); }

    static String client() { return token("/api/client/public/auth/login", "user", "User@123"); }

    static JsonPath post(String path, String token, Object body) {
        var request = RestAssured.given().baseUri(BASE).contentType("application/json").body(body);
        if (token != null) request.header("Authorization", "Bearer " + token);
        Response response = request.post(path);
        if (response.statusCode() >= 300) {
            throw new AssertionError("POST " + path + " -> " + response.statusCode() + " " + response.asString());
        }
        return response.jsonPath();
    }

    /** New main category + sub-category, returns the sub-category id. */
    static int subCategory(String token) {
        int main = post("/api/admin/categories", token, Map.of("name", unique("M6"))).getInt("data.id");
        return post("/api/admin/categories", token, Map.of("name", unique("S6"), "parentId", main)).getInt("data.id");
    }

    static int plant(String token, String name, double price, int quantity) {
        return post("/api/admin/plants", token, Map.of("name", name, "price", price,
                "quantity", quantity, "categoryId", subCategory(token))).getInt("data.id");
    }
}
