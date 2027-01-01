package steps;

import io.restassured.RestAssured;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

final class Data {
    static final String BASE = System.getProperty("baseUrl", "http://localhost:8080");

    static String unique(String prefix) {
        String suffix = String.valueOf(ThreadLocalRandom.current().nextInt(10000, 100000));
        String name = prefix + suffix;
        return name.length() <= 10 ? name : name.substring(0, 10);
    }

    static Response request(String method, String path, String token, Object body) {
        var request = RestAssured.given().baseUri(BASE).contentType("application/json");
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.body(body);
        return switch (method) {
            case "GET" -> request.get(path);
            case "POST" -> request.post(path);
            case "PUT" -> request.put(path);
            case "PATCH" -> request.patch(path);
            case "DELETE" -> request.delete(path);
            default -> throw new IllegalArgumentException(method);
        };
    }

    static String admin() {
        Response response = request("POST", "/api/admin/auth/login", null,
                Map.of("username", "admin", "password", "Admin@123"));
        if (response.statusCode() != 200) {
            throw new AssertionError("Admin login failed: " + response.statusCode() + " " + response.asString());
        }
        return response.jsonPath().getString("data.token");
    }

    static JsonPath post(String path, String token, Object body) {
        Response response = request("POST", path, token, body);
        if (response.statusCode() >= 300) {
            throw new AssertionError("POST " + path + " -> " + response.statusCode() + " " + response.asString());
        }
        return response.jsonPath();
    }

    static int createMain(String token, String name) {
        return post("/api/admin/categories", token, Map.of("name", name)).getInt("data.id");
    }

    static int createSub(String token, String name, int parentId) {
        return post("/api/admin/categories", token,
                Map.of("name", name, "parentId", parentId)).getInt("data.id");
    }

    static int createPlant(String token, String name, int categoryId) {
        return post("/api/admin/plants", token,
                Map.of("name", name, "price", 10.0, "quantity", 10, "categoryId", categoryId))
                .getInt("data.id");
    }
}
