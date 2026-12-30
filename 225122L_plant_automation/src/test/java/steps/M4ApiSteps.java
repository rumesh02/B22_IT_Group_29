package steps;

import io.cucumber.java.en.*;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Member 4 - Plant Management API tests (Rest Assured). */
public class M4ApiSteps {

    private String token;
    private int mainId;
    private int subId;
    private int plantId;
    private String name;       // name of the plant used in this scenario
    private int countBefore;
    private Response response;

    private RequestSpecification request() {
        return RestAssured.given().baseUri(Data.BASE).header("Authorization", "Bearer " + token);
    }

    private int plantCount() {
        return request().get("/api/admin/plants").jsonPath().getInt("data.totalElements");
    }

    @Given("an admin token, a main category and a sub-category")
    public void setUp() {
        token = Data.admin();
        mainId = Data.post("/api/admin/categories", token, Map.of("name", Data.unique("M"))).getInt("data.id");
        subId = Data.post("/api/admin/categories", token, Map.of("name", Data.unique("S"), "parentId", mainId))
                .getInt("data.id");
    }

    @Given("a plant named {string} exists")
    public void existing(String prefix) {
        name = Data.unique(prefix);
        plantId = Data.post("/api/admin/plants", token,
                Map.of("name", name, "price", 12.5, "quantity", 10, "categoryId", subId)).getInt("data.id");
    }

    @Given("that plant has one sale")
    public void hasSale() {
        Data.post("/api/admin/sales", token, Map.of("plantId", plantId, "quantity", 1));
    }

    private void create(String plantName, String price, String quantity, int categoryId) {
        countBefore = plantCount();
        String body = "{\"name\":\"" + plantName + "\",\"price\":" + price + ",\"quantity\":" + quantity
                + ",\"categoryId\":" + categoryId + "}";
        response = request().contentType("application/json").body(body).post("/api/admin/plants");
    }

    @When("I create a new plant {string} with price {word} and quantity {word}")
    public void createNew(String prefix, String price, String quantity) {
        name = Data.unique(prefix);
        create(name, price, quantity, subId);
    }

    @When("I create a plant with the exact name {string}, price {word} and quantity {word}")
    public void createExact(String exact, String price, String quantity) {
        create(exact, price, quantity, subId);
    }

    @When("I create a plant under the main category")
    public void createUnderMain() {
        create(Data.unique("Cactus"), "12.50", "10", mainId);
    }

    @When("I create the same plant name in capital letters")
    public void createDuplicate() {
        create(name.toUpperCase(), "12.5", "10", subId);
    }

    @When("I update that plant with price {word} and quantity {word}")
    public void update(String price, String quantity) {
        String body = "{\"name\":\"" + name + "\",\"price\":" + price + ",\"quantity\":" + quantity
                + ",\"categoryId\":" + subId + "}";
        response = request().contentType("application/json").body(body).put("/api/admin/plants/" + plantId);
    }

    @When("I delete that plant")
    public void delete() {
        response = request().delete("/api/admin/plants/" + plantId);
    }

    @When("I search plants by part of that name in upper and lower case within the main category")
    public void search() {
        String part = name.substring(1);
        for (String text : List.of(part.toLowerCase(), part.toUpperCase())) {
            response = request().queryParam("search", text).queryParam("categoryId", mainId).get("/api/admin/plants");
            assertEquals(200, response.statusCode(), response.asString());
            assertEquals(List.of(name), response.jsonPath().getList("data.content.name"), "search=" + text);
        }
    }

    @Then("the response status is {int}")
    public void status(int expected) {
        assertEquals(expected, response.statusCode(), response.asString());
    }

    @Then("the response message is {string}")
    public void message(String expected) {
        assertEquals(expected, response.jsonPath().getString("message"), response.asString());
    }

    @Then("the error for {string} is {string}")
    public void fieldError(String field, String expected) {
        assertEquals(expected, response.jsonPath().getString("errors." + field), response.asString());
    }

    @Then("the returned price is {double} and quantity is {int}")
    public void returned(double price, int quantity) {
        assertEquals(price, response.jsonPath().getDouble("data.price"), 0.001);
        assertEquals(quantity, response.jsonPath().getInt("data.quantity"));
    }

    @Then("reading the plant again shows price {double} and quantity {int}")
    public void reread(double price, int quantity) {
        response = request().get("/api/admin/plants/" + plantId);
        returned(price, quantity);
    }

    @Then("no plant has been added")
    public void notAdded() {
        assertEquals(countBefore, plantCount(), "number of plants changed");
    }

    @Then("the plant no longer exists")
    public void gone() {
        response = request().get("/api/admin/plants/" + plantId);
        status(404);
        message("Plant not found");
    }

    @Then("the plant still exists")
    public void stillThere() {
        assertEquals(200, request().get("/api/admin/plants/" + plantId).statusCode());
    }
}
