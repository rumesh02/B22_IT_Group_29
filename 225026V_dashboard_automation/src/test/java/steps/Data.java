package steps;

import io.restassured.RestAssured;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Shared API and test-data helpers for M1. */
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
        Response response = request(token).contentType("application/json").body(body).post(path);
        if (response.statusCode() >= 300) {
            throw new AssertionError("POST " + path + " -> " + response.statusCode() + " " + response.asString());
        }
        return response.jsonPath();
    }

    static io.restassured.specification.RequestSpecification request(String token) {
        var request = RestAssured.given().baseUri(BASE);
        if (token != null) request.header("Authorization", "Bearer " + token);
        return request;
    }

    static List<Map<String, ?>> allRows(String path, String token) {
        List<Map<String, ?>> rows = new ArrayList<>();
        int page = 1;
        int totalPages;
        do {
            Response response = request(token).queryParam("page", page).queryParam("size", 100).get(path);
            if (response.statusCode() != 200) {
                throw new AssertionError("GET " + path + " -> " + response.statusCode() + " " + response.asString());
            }
            List<Map<String, ?>> content = response.jsonPath().getList("data.content");
            if (content != null) rows.addAll(content);
            totalPages = response.jsonPath().getInt("data.totalPages");
            page++;
        } while (page <= totalPages);
        return rows;
    }

    static int totalElements(String path, String token) {
        Response response = request(token).queryParam("page", 1).queryParam("size", 1).get(path);
        if (response.statusCode() != 200) {
            throw new AssertionError("GET " + path + " -> " + response.statusCode() + " " + response.asString());
        }
        return response.jsonPath().getInt("data.totalElements");
    }

    static Category category(String token) {
        int mainId = post("/api/admin/categories", token,
                Map.of("name", unique("M1M"))).getInt("data.id");
        int subId = post("/api/admin/categories", token,
                Map.of("name", unique("M1S"), "parentId", mainId)).getInt("data.id");
        return new Category(mainId, subId);
    }

    static Plant plant(String token, String name, double price, int quantity) {
        int categoryId = category(token).subId();
        int id = post("/api/admin/plants", token, Map.of(
                "name", name,
                "price", price,
                "quantity", quantity,
                "categoryId", categoryId)).getInt("data.id");
        return new Plant(id, name, categoryId);
    }

    record Category(int mainId, int subId) { }
    record Plant(int id, String name, int categoryId) { }
}
