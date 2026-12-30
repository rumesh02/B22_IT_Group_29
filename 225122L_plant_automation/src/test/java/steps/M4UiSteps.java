package steps;

import io.cucumber.java.After;
import io.cucumber.java.Scenario;
import io.cucumber.java.en.*;
import io.restassured.RestAssured;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Member 4 - Plant Management UI tests (Selenium). */
public class M4UiSteps {

    private WebDriver driver;
    private WebDriverWait wait;
    private String token;
    private String main;   // main category name
    private String sub;    // sub-category name
    private int mainId;
    private int subId;

    // ---------- setup ----------

    @Given("the admin is on the web with a new main and sub-category")
    public void start() {
        token = Data.admin();
        main = Data.unique("M");
        sub = Data.unique("S");
        mainId = Data.post("/api/admin/categories", token, Map.of("name", main)).getInt("data.id");
        subId = category(sub);

        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1400,900");
        if (Boolean.getBoolean("headless")) options.addArguments("--headless=new");
        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        wait.ignoring(StaleElementReferenceException.class);

        open("/admin/login");
        type("login-username", "admin");
        type("login-password", "Admin@123");
        click("login-submit");
        wait.until(d -> d.getCurrentUrl().endsWith("/admin/dashboard"));
    }

    @After("@m4ui")
    public void close(Scenario scenario) {
        if (driver == null) return;
        if (scenario.isFailed()) {
            scenario.attach(((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES), "image/png", "failure");
        }
        try { Thread.sleep(Long.getLong("pause", 0)); } catch (InterruptedException ignored) { }
        driver.quit();
    }

    private int category(String name) {
        return Data.post("/api/admin/categories", token, Map.of("name", name, "parentId", mainId)).getInt("data.id");
    }

    private int plant(String name, double price, int quantity, int categoryId) {
        return Data.post("/api/admin/plants", token,
                Map.of("name", name, "price", price, "quantity", quantity, "categoryId", categoryId)).getInt("data.id");
    }

    private List<String> namesInApi(String search) {
        return RestAssured.given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                .queryParam("search", search).queryParam("size", 100)
                .get("/api/admin/plants").jsonPath().getList("data.content.name");
    }

    // ---------- page helpers ----------

    private static By id(String testId) { return By.cssSelector("[data-testid='" + testId + "']"); }

    private void open(String path) { driver.get(Data.BASE + path); }

    private WebElement visible(By by) {
        return wait.until(d -> {
            WebElement e = d.findElement(by);
            return e.isDisplayed() ? e : null;
        });
    }

    private void type(String testId, String text) {
        WebElement e = visible(id(testId));
        e.clear();
        e.sendKeys(text);
    }

    private void click(String testId) { visible(id(testId)).click(); }

    private static By row(String name) {
        return By.xpath("//tbody/tr[td[contains(@class,'plant-name') and text()='" + name + "']]");
    }

    private String cell(String name, String css) {
        return visible(row(name)).findElement(By.cssSelector(css)).getText();
    }

    private List<String> texts(String css) {
        return driver.findElements(By.cssSelector(css)).stream().map(WebElement::getText).toList();
    }

    /** Waits until the column shows exactly these values, in this order. */
    private void expect(String css, List<String> expected) {
        try {
            wait.until(d -> texts(css).equals(expected));
        } catch (TimeoutException e) {
            assertEquals(expected, texts(css));
        }
    }

    private void expectAlert(String message) {
        wait.until(d -> d.findElement(By.cssSelector("#page-alert .alert-text")).getText().equals(message));
    }

    private void fieldError(String field, String message) {
        assertEquals(message, visible(id("plant-" + field + "-error")).getText());
    }

    private void fillForm(String name, String price, String quantity) {
        open("/admin/plants/add");
        type("plant-name", name);
        new Select(visible(id("plant-category"))).selectByVisibleText(sub);
        type("plant-price", price);
        type("plant-quantity", quantity);
    }

    private void onList() { wait.until(d -> d.getCurrentUrl().contains("/admin/plants") && !d.getCurrentUrl().contains("/add") && !d.getCurrentUrl().contains("/edit")); }

    /** Waits for the Bootstrap dialog to finish fading in before clicking. */
    private void answerDialog(String button) {
        wait.until(d -> "1".equals(d.findElement(id("confirm-dialog")).getCssValue("opacity")));
        click(button);
        wait.until(d -> d.findElements(id("confirm-dialog")).stream().noneMatch(WebElement::isDisplayed));
    }

    private void clickDelete(String name) {
        visible(row(name)).findElement(By.cssSelector(".btn-delete")).click();
    }

    // ---------- test cases ----------

    @Then("the plant list shows the details and actions of each plant in name order")
    public void listColumns() {
        String prefix = Data.unique("Aloe");
        plant(prefix + "-B", 10, 8, subId);
        plant(prefix + "-A", 14.5, 19, subId);
        open("/admin/plants?search=" + prefix);
        expect("td.plant-name", List.of(prefix + "-A", prefix + "-B"));
        assertEquals("14.50", cell(prefix + "-A", ".plant-price"));
        assertEquals("19", cell(prefix + "-A", ".quantity-value"));
        assertEquals(sub, cell(prefix + "-A", ".category-sub"));
        visible(row(prefix + "-A")).findElement(By.cssSelector(".btn-edit"));
        visible(row(prefix + "-A")).findElement(By.cssSelector(".btn-delete"));
        visible(id("add-plant"));
    }

    @Then("only plants with quantity below 5 show the Low badge")
    public void lowBadge() {
        String zero = Data.unique("LowZero"), four = Data.unique("LowFour"), five = Data.unique("NotLow");
        plant(zero, 10, 0, subId);
        plant(four, 10, 4, subId);
        plant(five, 10, 5, subId);
        open("/admin/plants?categoryId=" + subId);
        assertTrue(cell(zero, ".plant-quantity").contains("Low"), "0 should be Low");
        assertTrue(cell(four, ".plant-quantity").contains("Low"), "4 should be Low");
        assertFalse(cell(five, ".plant-quantity").contains("Low"), "5 should NOT be Low");
    }

    @Then("searching for {string} shows the empty message")
    public void emptySearch(String text) {
        open("/admin/plants");
        type("plant-search", text);
        click("plant-search-button");
        assertEquals("No plants found", visible(id("plants-empty")).getText());
    }

    @Then("searching by part of a name ignores letter case")
    public void partialSearch() {
        String name = Data.unique("Aloe");
        plant(name, 10, 8, subId);
        String digits = name.substring(4);
        for (String text : List.of("ALOE" + digits, "oe" + digits)) {
            open("/admin/plants");
            type("plant-search", text);
            click("plant-search-button");
            expect("td.plant-name", List.of(name));
        }
    }

    @Then("filtering by main category and then sub-category shows the right plants")
    public void filter() {
        String other = Data.unique("H");
        int otherId = category(other);
        String a = Data.unique("Aaa"), b = Data.unique("Bbb");
        plant(a, 10, 8, subId);
        plant(b, 10, 8, otherId);
        open("/admin/plants");
        wait.until(d -> d.findElement(id("plant-category-filter")).getText().contains(sub));
        new Select(visible(id("plant-category-filter"))).selectByVisibleText("All " + main);
        expect("td.plant-name", List.of(a, b));
        new Select(visible(id("plant-category-filter"))).selectByVisibleText(sub);
        expect("td.plant-name", List.of(a));
    }

    @Then("sorting by price works ascending and descending")
    public void sort() {
        plant(Data.unique("Mid"), 10, 8, subId);
        plant(Data.unique("High"), 20, 8, subId);
        plant(Data.unique("Low"), 5, 8, subId);
        open("/admin/plants?categoryId=" + subId);
        By header = By.cssSelector("th[data-sort='price'] button");
        visible(By.cssSelector("td.plant-price"));
        visible(header).click();
        expect("td.plant-price", List.of("5.00", "10.00", "20.00"));
        visible(header).click();
        expect("td.plant-price", List.of("20.00", "10.00", "5.00"));
    }

    @Then("adding a valid plant saves it and shows it in the list")
    public void addValid() {
        String name = Data.unique("Fern");
        fillForm(name, "12.5", "8");
        click("plant-save");
        onList();
        expectAlert("Plant created successfully");
        open("/admin/plants?search=" + name);
        assertEquals("12.50", cell(name, ".plant-price"));
        assertEquals("8", cell(name, ".quantity-value"));
    }

    @Then("saving an empty form shows all the required messages")
    public void emptyForm() {
        open("/admin/plants/add");
        click("plant-save");
        fieldError("name", "Plant name is required");
        fieldError("price", "Price is required");
        fieldError("quantity", "Quantity is required");
        fieldError("category", "Category is required");
    }

    @Then("spaces around the plant name are removed when saved")
    public void trimmed() {
        String name = Data.unique("Cactus");
        fillForm("  " + name + "  ", "15", "4");
        click("plant-save");
        onList();
        expectAlert("Plant created successfully");
        assertEquals(List.of(name), namesInApi(name));
    }

    @Then("a price above the maximum is rejected")
    public void priceTooHigh() {
        String name = Data.unique("Palm");
        fillForm(name, "10000.01", "5");
        click("plant-save");
        fieldError("price", "Price cannot exceed 10000.00");
        assertTrue(namesInApi(name).isEmpty(), "plant was created");
    }

    @Then("the category dropdown lists only sub-categories")
    public void dropdown() {
        open("/admin/plants/add");
        visible(id("plant-category"));
        List<String> options = new Select(driver.findElement(id("plant-category"))).getOptions()
                .stream().map(o -> o.getAttribute("textContent")).toList();
        assertTrue(options.contains(sub), "sub-category missing");
        assertFalse(options.contains(main), "main category listed");
    }

    @Then("editing a plant saves the new price and quantity")
    public void edit() {
        String name = Data.unique("Fern");
        plant(name, 10, 8, subId);
        open("/admin/plants?search=" + name);
        visible(row(name)).findElement(By.cssSelector(".btn-edit")).click();
        type("plant-price", "20.5");
        type("plant-quantity", "15");
        click("plant-save");
        onList();
        expectAlert("Plant updated successfully");
        open("/admin/plants?search=" + name);
        assertEquals("20.50", cell(name, ".plant-price"));
        assertEquals("15", cell(name, ".quantity-value"));
    }

    @Then("the edit page of a missing plant shows {string}")
    public void missing(String message) {
        open("/admin/plants/edit/999999");
        assertEquals(message, visible(id("plant-not-found")).getText());
    }

    @Then("delete can be cancelled and then confirmed")
    public void delete() {
        String name = Data.unique("Ivy");
        plant(name, 10, 8, subId);
        open("/admin/plants?search=" + name);
        clickDelete(name);
        answerDialog("confirm-cancel");
        visible(row(name));
        clickDelete(name);
        answerDialog("confirm-ok");
        expectAlert("Plant deleted successfully");
        wait.until(d -> d.findElements(row(name)).isEmpty());
    }

    @Then("a plant with sales cannot be deleted")
    public void deleteBlocked() {
        String name = Data.unique("Aloe");
        int plantId = plant(name, 10, 8, subId);
        Data.post("/api/admin/sales", token, Map.of("plantId", plantId, "quantity", 1));
        open("/admin/plants?search=" + name);
        clickDelete(name);
        answerDialog("confirm-ok");
        expectAlert("Plant cannot be deleted because it has sales records.");
        visible(row(name));
    }

    @Then("a duplicate name in different letter case is rejected")
    public void duplicate() {
        String name = Data.unique("Snake");
        plant(name, 10, 8, subId);
        fillForm(name.toLowerCase(), "12.5", "3");
        click("plant-save");
        fieldError("name", "Plant name already exists");
        assertEquals(List.of(name), namesInApi(name));
    }

    @Then("cancel returns to the list without creating a plant")
    public void cancel() {
        String name = Data.unique("Temp");
        open("/admin/plants/add");
        type("plant-name", name);
        type("plant-price", "5");
        click("plant-cancel");
        onList();
        assertTrue(namesInApi(name).isEmpty(), "plant was created");
    }
}
