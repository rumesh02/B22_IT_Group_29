package steps;

import io.cucumber.java.en.When;
import io.restassured.response.Response;

import java.util.*;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

/** M3 category-management API scenarios. */
public class M3ApiSteps {
    private String token;
    private Response response;

    @When("I execute API test case {string}")
    public void execute(String testId) {
        token = Data.admin();
        switch (testId) {
            case "TC-061" -> createMain();
            case "TC-062" -> createSub();
            case "TC-063" -> invalidName(" ");
            case "TC-064" -> invalidName("Ab");
            case "TC-065" -> invalidName("Abcdefghijk");
            case "TC-066" -> duplicateName();
            case "TC-067" -> sameNameDifferentParent();
            case "TC-068" -> parentIsSubCategory();
            case "TC-069" -> ownParent();
            case "TC-070" -> moveMainWithSub();
            case "TC-071" -> subWithPlantToMain();
            case "TC-072" -> deleteMainWithSub();
            case "TC-073" -> deleteSubWithPlants();
            case "TC-074" -> deleteUnused();
            case "TC-075" -> searchAndSort();
            case "TC-186" -> plantPagination();
            default -> throw new IllegalArgumentException("Unknown API test case: " + testId);
        }
    }

    private void createMain() {
        String name = Data.unique("M");
        response = post("/api/admin/categories", Map.of("name", name));
        assertEquals(201, response.statusCode(), response.asString());
        assertTrue(response.jsonPath().getBoolean("success"));
        assertEquals(name, response.jsonPath().getString("data.name"));
        assertNull(response.jsonPath().get("data.parentId"));
    }

    private void createSub() {
        int mainId = Data.createMain(token, Data.unique("M"));
        String name = Data.unique("S");
        response = post("/api/admin/categories", Map.of("name", name, "parentId", mainId));
        assertEquals(201, response.statusCode(), response.asString());
        assertEquals(mainId, response.jsonPath().getInt("data.parentId"));
    }

    private void invalidName(String name) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("parentId", null);
        response = post("/api/admin/categories", body);
        assertEquals(400, response.statusCode(), response.asString());
        assertEquals("Validation failed", response.jsonPath().getString("message"));
        String expected = name.trim().isEmpty()
                ? "Category name is required"
                : "Category name must be between 3 and 10 characters";
        assertEquals(expected, response.jsonPath().getString("errors.name"), response.asString());
    }

    private void duplicateName() {
        String name = Data.unique("OUT");
        int mainId = Data.createMain(token, name);
        Map<String, Object> body = new HashMap<>();
        body.put("name", name.toUpperCase());
        body.put("parentId", null);
        response = post("/api/admin/categories", body);
        assertEquals(409, response.statusCode(), response.asString());
        assertEquals("Category name already exists",
                response.jsonPath().getString("errors.name"), response.asString());
    }

    private void sameNameDifferentParent() {
        int indoor = Data.createMain(token, Data.unique("In"));
        int outdoor = Data.createMain(token, Data.unique("Out"));
        String name = Data.unique("S");
        Data.createSub(token, name, outdoor);
        response = post("/api/admin/categories", Map.of("name", name, "parentId", indoor));
        assertEquals(201, response.statusCode(), response.asString());
        assertEquals(indoor, response.jsonPath().getInt("data.parentId"));
    }

    private void parentIsSubCategory() {
        int mainId = Data.createMain(token, Data.unique("M"));
        int subId = Data.createSub(token, Data.unique("S"), mainId);
        response = post("/api/admin/categories",
                Map.of("name", Data.unique("C"), "parentId", subId));
        assertEquals(400, response.statusCode(), response.asString());
        assertEquals("Parent category must be a main category",
                response.jsonPath().getString("errors.parentId"), response.asString());
    }

    private void ownParent() {
        int id = Data.createMain(token, Data.unique("M"));
        response = put("/api/admin/categories/" + id,
                Map.of("name", "Changed", "parentId", id));
        assertEquals(400, response.statusCode(), response.asString());
        assertEquals("A category cannot be its own parent",
                response.jsonPath().getString("errors.parentId"), response.asString());
    }

    private void moveMainWithSub() {
        int source = Data.createMain(token, Data.unique("M"));
        int target = Data.createMain(token, Data.unique("N"));
        Data.createSub(token, Data.unique("S"), source);
        response = put("/api/admin/categories/" + source,
                Map.of("name", "Moved", "parentId", target));
        assertEquals(400, response.statusCode(), response.asString());
        assertEquals("A category with sub-categories cannot be moved under another category",
                response.jsonPath().getString("errors.parentId"), response.asString());
    }

    private void subWithPlantToMain() {
        int mainId = Data.createMain(token, Data.unique("M"));
        int subId = Data.createSub(token, Data.unique("S"), mainId);
        Data.createPlant(token, Data.unique("P"), subId);
        Map<String, Object> body = new HashMap<>();
        body.put("name", "Demoted");
        body.put("parentId", null);
        response = put("/api/admin/categories/" + subId, body);
        assertEquals(400, response.statusCode(), response.asString());
        assertEquals("A category with plants must stay a sub-category",
                response.jsonPath().getString("errors.parentId"), response.asString());
    }

    private void deleteMainWithSub() {
        int mainId = Data.createMain(token, Data.unique("M"));
        Data.createSub(token, Data.unique("S"), mainId);
        response = delete("/api/admin/categories/" + mainId);
        assertEquals(409, response.statusCode(), response.asString());
        assertTrue(response.jsonPath().getString("message").contains("1 sub-category"),
                response.asString());
    }

    private void deleteSubWithPlants() {
        int mainId = Data.createMain(token, Data.unique("M"));
        int subId = Data.createSub(token, Data.unique("S"), mainId);
        Data.createPlant(token, Data.unique("P"), subId);
        Data.createPlant(token, Data.unique("Q"), subId);
        response = delete("/api/admin/categories/" + subId);
        assertEquals(409, response.statusCode(), response.asString());
        assertTrue(response.jsonPath().getString("message").contains("2 plants"),
                response.asString());
    }

    private void deleteUnused() {
        int id = Data.createMain(token, Data.unique("Spare"));
        response = delete("/api/admin/categories/" + id);
        assertEquals(200, response.statusCode(), response.asString());
        assertEquals("Category deleted successfully", response.jsonPath().getString("message"));
        Response get = get("/api/admin/categories/" + id);
        assertEquals(404, get.statusCode(), get.asString());
    }

    private void searchAndSort() {
        String name = "Out" + Data.unique("X").substring(3);
        Data.createMain(token, name);
        Response out = get("/api/admin/categories");
        assertEquals(200, out.statusCode(), out.asString());

        response = given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                .queryParam("search", "out").queryParam("sortBy", "name")
                .queryParam("sortDir", "desc").queryParam("size", 100)
                .get("/api/admin/categories");
        assertEquals(200, response.statusCode(), response.asString());
        List<String> names = response.jsonPath().getList("data.content.name");
        assertNotNull(names);
        assertTrue(names.stream().allMatch(n -> n.toLowerCase().contains("out")), names.toString());
        List<String> lowerNames = names.stream().map(String::toLowerCase).toList();
        List<String> sortedNames = lowerNames.stream().sorted(Comparator.reverseOrder()).toList();
        assertEquals(sortedNames, lowerNames);
    }

    private void plantPagination() {
        Response full = given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                .queryParam("size", 100).get("/api/admin/plants");
        assertEquals(200, full.statusCode(), full.asString());
        List<Integer> ids = full.jsonPath().getList("data.content.id", Integer.class);
        if (ids == null || ids.size() < 11) return;

        Set<Integer> acrossPages = new HashSet<>();
        int total = full.jsonPath().getInt("data.totalElements");
        int totalPages = full.jsonPath().getInt("data.totalPages");
        for (int page = 1; page <= totalPages; page++) {
            Response pageResponse = given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                    .queryParam("page", page).queryParam("size", 10).get("/api/admin/plants");
            assertEquals(200, pageResponse.statusCode(), pageResponse.asString());
            List<Integer> pageIds = pageResponse.jsonPath().getList("data.content.id", Integer.class);
            if (pageIds != null) acrossPages.addAll(pageIds);
        }
        assertEquals(total, acrossPages.size(), "Plant pagination skipped or duplicated records");
    }

    private Response post(String path, Object body) {
        return given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                .contentType("application/json").body(body).post(path);
    }

    private Response put(String path, Object body) {
        return given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                .contentType("application/json").body(body).put(path);
    }

    private Response get(String path) {
        return given().baseUri(Data.BASE).header("Authorization", "Bearer " + token).get(path);
    }

    private Response delete(String path) {
        return given().baseUri(Data.BASE).header("Authorization", "Bearer " + token).delete(path);
    }
}
