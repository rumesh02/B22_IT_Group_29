package steps;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import io.cucumber.java.en.When;
import io.restassured.response.Response;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

/** M5 sales management browser scenarios. */
public class M5UiSteps {
    private WebDriver driver;
    private String adminToken;

    @Before("@m5ui")
    public void startBrowser() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1400,900");
        if (Boolean.getBoolean("headless")) options.addArguments("--headless=new");
        driver = new ChromeDriver(options);
        adminToken = Data.admin();
        open("/admin/login");
        type("login-username", "admin");
        type("login-password", "Admin@123");
        click("login-submit");
        waitFor().until(d -> d.getCurrentUrl().endsWith("/admin/dashboard"));
    }

    @After("@m5ui")
    public void closeBrowser(Scenario scenario) {
        if (driver == null) return;
        if (scenario.isFailed()) {
            scenario.attach(((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES),
                    "image/png", "failure");
        }
        driver.quit();
    }

    @When("I execute UI test case {string}")
    public void execute(String testId) {
        switch (testId) {
            case "TC-139" -> listColumnsAndOrder();
            case "TC-140" -> customerColumn();
            case "TC-141" -> searchPlantAndCustomer();
            case "TC-142" -> filterCustomerType();
            case "TC-143" -> soldDateRange();
            case "TC-144" -> sortTotalPrice();
            case "TC-145" -> emptySearch();
            case "TC-146" -> deleteRestoresStock();
            case "TC-147" -> plantDropdown();
            case "TC-148" -> completeSale();
            case "TC-149" -> rejectAboveStock();
            case "TC-150" -> rejectZeroQuantity();
            case "TC-151" -> requirePlant();
            case "TC-152" -> stockChangedWhileFormOpen();
            case "TC-153" -> cancelSale();
            case "TC-187" -> purchaseDateUsesColomboTime();
            default -> throw new IllegalArgumentException("Unknown UI test case: " + testId);
        }
    }

    private void listColumnsAndOrder() {
        Data.Plant first = createPlant(Data.unique("M5List"), 10, 10);
        Data.Plant second = createPlant(Data.unique("M5List"), 20, 10);
        createSale(first, 1);
        createSale(second, 1);
        open("/admin/sales");

        List<String> headers = driver.findElements(By.cssSelector("[data-testid='sales-table'] thead th"))
                .stream().map(WebElement::getText).map(String::trim).toList();
        assertEquals(List.of("Plant", "Quantity", "Total price", "Sold date", "Customer", "Actions"), headers);
        List<String> dates = driver.findElements(By.cssSelector("[data-testid='sales-table'] tbody tr"))
                .stream().map(row -> row.findElement(By.cssSelector(".sale-date")).getAttribute("title")).toList();
        assertEquals(dates.stream().sorted(Comparator.reverseOrder()).toList(), dates);
        visible("sell-plant");
        assertTrue(rows().stream().allMatch(row -> !row.findElements(By.cssSelector(".btn-delete")).isEmpty()));
    }

    private void customerColumn() {
        Data.Plant adminPlant = createPlant(Data.unique("M5Admin"), 10, 10);
        createSale(adminPlant, 1);
        Data.Identity client = Data.existingClient();
        Data.Plant clientPlant = createPlant(Data.unique("M5Client"), 12, 10);
        Data.post("/api/client/purchases", Data.client(),
                Map.of("plantId", clientPlant.id(), "quantity", 1));
        open("/admin/sales");
        search(client.username());
        assertTrue(rows().stream().anyMatch(row -> row.getText().contains(client.username())));
        search(adminPlant.name());
        assertTrue(rows().stream().anyMatch(row -> row.getText().contains("Admin")));
    }

    private void searchPlantAndCustomer() {
        Data.Plant plant = createPlant(Data.unique("M5Lookup"), 10, 10);
        createSale(plant, 1);
        search(plant.name().substring(2).toLowerCase());
        assertTrue(rows().stream().anyMatch(row -> row.getText().contains(plant.name())));
        search("ADMIN");
        assertTrue(rows().stream().anyMatch(row -> row.getText().contains("Admin")));
    }

    private void filterCustomerType() {
        Data.Plant adminPlant = createPlant(Data.unique("M5FilterA"), 10, 10);
        createSale(adminPlant, 1);
        Data.Identity client = Data.existingClient();
        Data.Plant clientPlant = createPlant(Data.unique("M5FilterC"), 12, 10);
        Data.post("/api/client/purchases", Data.client(),
                Map.of("plantId", clientPlant.id(), "quantity", 1));
        open("/admin/sales");

        new Select(visible("sale-customer-type")).selectByVisibleText("Admin");
        applyFilters();
        waitForCustomers(names -> names.stream().allMatch("Admin"::equals));

        new Select(visible("sale-customer-type")).selectByVisibleText("Client");
        applyFilters();
        waitForCustomers(names -> names.contains(client.username()) && !names.contains("Admin"));
    }

    private void soldDateRange() {
        Data.Plant plant = createPlant(Data.unique("M5Date"), 10, 10);
        createSale(plant, 1);
        open("/admin/sales");
        String today = java.time.LocalDate.now(ZoneId.of("Asia/Colombo")).toString();
        setDate("sale-sold-from", today);
        setDate("sale-sold-to", today);
        applyFilters();
        assertTrue(anyRowContains(plant.name()));

        setDate("sale-sold-from", "2026-11-20");
        setDate("sale-sold-to", "2026-11-10");
        applyFilters();
        assertEquals("\"Sold to\" must be on or after \"Sold from\"",
                visible("sale-sold-to-error").getText());
    }

    private void sortTotalPrice() {
        String marker = Data.unique("M5Sort");
        Data.Plant cheap = createPlant(marker + "A", 8, 10);
        Data.Plant middle = createPlant(marker + "B", 14, 10);
        Data.Plant expensive = createPlant(marker + "C", 25, 10);
        createSale(cheap, 1);
        createSale(middle, 1);
        createSale(expensive, 1);
        search(marker);
        By header = By.cssSelector("th[data-sort='totalPrice'] button");
        visible("sales-table");
        visibleElement(header).click();
        waitFor().until(d -> totalPrices().equals(List.of("8.00", "14.00", "25.00")));
        assertEquals(List.of("8.00", "14.00", "25.00"), totalPrices());
        visibleElement(header).click();
        waitFor().until(d -> totalPrices().equals(List.of("25.00", "14.00", "8.00")));
        assertEquals(List.of("25.00", "14.00", "8.00"), totalPrices());
    }

    private void emptySearch() {
        open("/admin/sales");
        search(Data.unique("zzzzzz"));
        assertEquals("No sales found", visible("sales-empty").getText());
    }

    private void deleteRestoresStock() {
        Data.Plant plant = createPlant(Data.unique("M5DeleteUi"), 10, 10);
        int saleId = createSale(plant, 3);
        open("/admin/sales");
        answerDelete(plant.name());
        assertEquals("Sale deleted successfully", alert());
        assertEquals(10, Data.quantity(adminToken, plant.id()));
        Response remaining = given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken)
                .queryParam("search", plant.name()).queryParam("size", 100).get("/api/admin/sales");
        List<Map<String, ?>> remainingRows = remaining.jsonPath().getList("data.content");
        assertNotNull(remainingRows, remaining.asString());
        assertTrue(remainingRows.stream()
                .noneMatch(item -> ((Number) item.get("id")).intValue() == saleId), remaining.asString());
    }

    private void plantDropdown() {
        Data.Plant alpha = createPlant("Alpha" + Data.unique("M5"), 10, 4);
        Data.Plant sale = createPlant("Sale" + Data.unique("M5"), 10, 10);
        createPlant("Zero" + Data.unique("M5"), 10, 0);
        open("/admin/sales/new");
        Select plants = new Select(visible("sell-plant-select"));
        List<String> options = plants.getOptions().stream().map(option -> option.getAttribute("textContent"))
                .filter(text -> text != null && !text.isBlank()).toList();
        assertTrue(options.stream().anyMatch(text -> text.contains(alpha.name()) && text.contains("4")));
        assertTrue(options.stream().anyMatch(text -> text.contains(sale.name()) && text.contains("10")));
        assertFalse(options.stream().anyMatch(text -> text.startsWith("Zero")));
        List<String> names = options.stream().filter(text -> text.contains("(Stock:"))
                .map(text -> text.substring(0, text.indexOf(" (Stock:"))).toList();
        assertEquals(names.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList(), names);
    }

    private void completeSale() {
        Data.Plant plant = createPlant(Data.unique("M5Complete"), 10, 10);
        openSellForm(plant, "3");
        click("sell-submit");
        waitFor().until(d -> d.getCurrentUrl().endsWith("/admin/sales"));
        assertEquals("Sale completed successfully", alert());
        assertEquals(7, Data.quantity(adminToken, plant.id()));
        search(plant.name());
        assertTrue(rows().stream().anyMatch(row -> row.getText().contains("Admin")));
    }

    private void rejectAboveStock() {
        Data.Plant plant = createPlant(Data.unique("M5Above"), 10, 7);
        openSellForm(plant, "8");
        click("sell-submit");
        assertEquals("Only 7 items available in stock", visible("sell-quantity-error").getText());
        assertEquals(7, Data.quantity(adminToken, plant.id()));
    }

    private void rejectZeroQuantity() {
        Data.Plant plant = createPlant(Data.unique("M5ZeroQty"), 10, 10);
        openSellForm(plant, "0");
        click("sell-submit");
        assertEquals("Quantity must be greater than 0", visible("sell-quantity-error").getText());
    }

    private void requirePlant() {
        open("/admin/sales/new");
        type("sell-quantity", "1");
        click("sell-submit");
        assertEquals("Plant is required", visible("sell-plant-error").getText());
    }

    private void stockChangedWhileFormOpen() {
        Data.Plant plant = createPlant(Data.unique("M5LastTwo"), 10, 2);
        openSellForm(plant, "2");
        Response concurrentSale = given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken)
                .contentType("application/json")
                .body(Map.of("plantId", plant.id(), "quantity", 2)).post("/api/admin/sales");
        assertEquals(201, concurrentSale.statusCode(), concurrentSale.asString());
        click("sell-submit");
        assertEquals("This plant is out of stock", visible("page-alert").getText().trim());
        assertEquals(0, Data.quantity(adminToken, plant.id()));
    }

    private void cancelSale() {
        Data.Plant plant = createPlant(Data.unique("M5Cancel"), 10, 10);
        openSellForm(plant, "1");
        click("sell-cancel");
        waitFor().until(d -> d.getCurrentUrl().endsWith("/admin/sales"));
        Response response = given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken)
                .queryParam("search", plant.name()).get("/api/admin/sales");
        assertEquals(0, response.jsonPath().getInt("data.totalElements"), response.asString());
        assertEquals(10, Data.quantity(adminToken, plant.id()));
    }

    private void purchaseDateUsesColomboTime() {
        Data.Plant plant = createPlant(Data.unique("M5DateUi"), 12.5, 10);
        Data.post("/api/client/purchases", Data.client(), Map.of("plantId", plant.id(), "quantity", 1));

        open("/client/login");
        type("login-username", "user");
        type("login-password", "User@123");
        click("login-submit");
        waitFor().until(d -> d.getCurrentUrl().endsWith("/client/plants"));
        open("/client/purchases");
        WebElement row = waitFor().until(d -> d.findElements(By.cssSelector(
                        "[data-testid='purchases-table'] tbody tr"))
                .stream().filter(item -> item.getText().contains(plant.name())).findFirst().orElse(null));
        WebElement date = row.findElement(By.cssSelector(".purchase-date"));
        Instant instant = Instant.parse(date.getAttribute("title"));
        String expected = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.UK)
                .withZone(ZoneId.of("Asia/Colombo")).format(instant);
        assertEquals(expected, date.getText(), "purchase date should be rendered in Sri Lanka time");
    }

    private Data.Plant createPlant(String name, double price, int quantity) {
        return Data.plant(adminToken, name, price, quantity);
    }

    private int createSale(Data.Plant plant, int quantity) {
        return Data.post("/api/admin/sales", adminToken,
                Map.of("plantId", plant.id(), "quantity", quantity)).getInt("data.id");
    }

    private void openSellForm(Data.Plant plant, String quantity) {
        open("/admin/sales/new");
        new Select(visible("sell-plant-select")).selectByValue(String.valueOf(plant.id()));
        type("sell-quantity", quantity);
    }

    /** Searches the sales list and waits for the results to replace the rows that were there before. */
    private void search(String text) {
        open("/admin/sales");
        type("sale-search", text);
        WebElement oldRow = visibleElement(By.cssSelector("[data-testid='sales-table'] tbody tr"));
        click("sale-search-button");
        waitFor().until(ExpectedConditions.stalenessOf(oldRow));
        waitFor().until(d -> !rows().isEmpty()
                || !d.findElements(testId("sales-empty")).isEmpty());
    }

    private void applyFilters() {
        click("sale-search-button");
    }

    private void answerDelete(String plantName) {
        WebElement row = row(plantName);
        row.findElement(By.cssSelector(".btn-delete")).click();
        waitFor().until(d -> "1".equals(d.findElement(testId("confirm-dialog")).getCssValue("opacity")));
        click("confirm-ok");
        waitFor().until(d -> d.findElements(testId("confirm-dialog")).stream().noneMatch(WebElement::isDisplayed));
    }

    private WebElement row(String plantName) {
        return waitFor().until(d -> rows().stream()
                .filter(item -> item.getText().contains(plantName)).findFirst().orElse(null));
    }

    private List<WebElement> rows() {
        return driver.findElements(By.cssSelector("[data-testid='sales-table'] tbody tr"));
    }

    /** Staleness-tolerant check that some sales row contains the given text. */
    private boolean anyRowContains(String text) {
        return Boolean.TRUE.equals(waitFor().until(d -> {
            try {
                return rows().stream().anyMatch(row -> row.getText().contains(text));
            } catch (StaleElementReferenceException e) {
                return null; // retry until the table stops re-rendering
            }
        }));
    }

    /** Waits until the Customer column matches; stale rows are retried because filtering re-renders the table. */
    private void waitForCustomers(Predicate<List<String>> expected) {
        waitFor().until(d -> {
            List<String> names = d.findElements(By.cssSelector("[data-testid='sales-table'] tbody .sale-customer"))
                    .stream().map(WebElement::getText).toList();
            return !names.isEmpty() && expected.test(names);
        });
    }

    private List<String> totalPrices() {
        return driver.findElements(By.cssSelector("[data-testid='sales-table'] tbody .sale-total"))
                .stream().map(WebElement::getText).toList();
    }

    private String alert() {
        return visible("page-alert").findElement(By.cssSelector(".alert-text")).getText();
    }

    private void open(String path) {
        driver.get(Data.BASE + path);
    }

    private void type(String testId, String text) {
        WebElement input = visible(testId);
        input.clear();
        input.sendKeys(text);
    }

    /** Sets a date input (yyyy-MM-dd) directly, because typed dates depend on the browser's language. */
    private void setDate(String testId, String isoDate) {
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].value = arguments[1];"
                        + "arguments[0].dispatchEvent(new Event('input', {bubbles: true}));"
                        + "arguments[0].dispatchEvent(new Event('change', {bubbles: true}));",
                visible(testId), isoDate);
    }

    private void click(String testId) {
        visible(testId).click();
    }

    private WebElement visible(String testId) {
        return waitFor().until(d -> {
            WebElement element = d.findElement(testId(testId));
            return element.isDisplayed() ? element : null;
        });
    }

    private WebElement visibleElement(By locator) {
        return waitFor().until(d -> {
            WebElement element = d.findElement(locator);
            return element.isDisplayed() ? element : null;
        });
    }

    private WebDriverWait waitFor() {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));
        wait.ignoring(StaleElementReferenceException.class);
        return wait;
    }

    private By testId(String value) {
        return By.cssSelector("[data-testid='" + value + "']");
    }
}
