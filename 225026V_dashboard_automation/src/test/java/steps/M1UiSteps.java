package steps;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import io.cucumber.java.en.When;
import io.restassured.response.Response;
import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

/** M1 dashboard and navigation browser scenarios. */
public class M1UiSteps {
    private WebDriver driver;
    private String adminToken;

    @Before("@m1ui")
    public void startBrowser() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1400,900");
        if (Boolean.getBoolean("headless")) options.addArguments("--headless=new");
        driver = new ChromeDriver(options);
    }

    @After("@m1ui")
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
            case "TC-016" -> dashboardCards();
            case "TC-017" -> categoryCounts();
            case "TC-018" -> lowStockCount();
            case "TC-019" -> salesCounts();
            case "TC-020" -> clientCounts();
            case "TC-021" -> dashboardUpdatesAfterSale();
            case "TC-022" -> activeNavigation();
            case "TC-023" -> guestAdminCategories();
            case "TC-024" -> guestProtectedAdminPages();
            case "TC-025" -> guestClientPurchases();
            case "TC-026" -> clientCannotOpenAdmin();
            case "TC-027" -> clientRootRedirect();
            case "TC-028" -> guestClientHeader();
            case "TC-029" -> loggedInClientHeader();
            case "TC-030" -> timestampsUseColomboTime();
            case "TC-185" -> dashboardCardLinks();
            default -> throw new IllegalArgumentException("Unknown UI test case: " + testId);
        }
    }

    private void dashboardCards() {
        loginAdmin();
        open("/admin/dashboard");
        for (String metric : List.of(
                "dashboard-main-categories", "dashboard-sub-categories",
                "dashboard-total-plants", "dashboard-low-stock",
                "dashboard-total-sales", "dashboard-total-revenue",
                "dashboard-total-users", "dashboard-active-users", "dashboard-inactive-users")) {
            assertFalse(value(metric).isBlank(), metric + " did not load");
        }
        assertTrue(driver.findElements(By.xpath("//h2[normalize-space()='Categories']")).size() > 0);
        assertTrue(driver.findElements(By.xpath("//h2[normalize-space()='Plants']")).size() > 0);
        assertTrue(driver.findElements(By.xpath("//h2[normalize-space()='Sales']")).size() > 0);
        assertTrue(driver.findElements(By.xpath("//h2[normalize-space()='Client Users']")).size() > 0);
    }

    private void categoryCounts() {
        loginAdmin();
        open("/admin/dashboard");
        List<Map<String, ?>> categories = Data.allRows("/api/admin/categories", adminToken());
        long main = categories.stream().filter(row -> row.get("parentId") == null).count();
        assertEquals(main, number("dashboard-main-categories"));
        assertEquals(categories.size() - main, number("dashboard-sub-categories"));
    }

    private void lowStockCount() {
        loginAdmin();
        open("/admin/dashboard");
        long dashboardLow = number("dashboard-low-stock");
        List<Map<String, ?>> plants = Data.allRows("/api/admin/plants", adminToken());
        long expectedLow = plants.stream()
                .filter(row -> ((Number) row.get("quantity")).intValue() < 5).count();
        assertEquals(expectedLow, dashboardLow, "dashboard low-stock count is incorrect");

        int totalPlants = Data.totalElements("/api/admin/plants", adminToken());
        int totalPages = (totalPlants + 99) / 100;
        long visibleBadges = 0;
        for (int page = 1; page <= totalPages; page++) {
            open("/admin/plants?page=" + page + "&size=100");
            String pageStart = "Showing " + ((page - 1) * 100 + 1);
            waitFor().until(d -> d.findElement(id("list-summary")).getText().startsWith(pageStart)
                    && d.findElement(id("list-summary")).getText().contains("of " + totalPlants + " plants"));
            visibleBadges += driver.findElements(By.cssSelector("td.plant-quantity")).stream()
                    .filter(cell -> cell.getText().contains("Low")).count();
        }
        assertEquals(dashboardLow, visibleBadges,
                "plant-list Low badges should match the dashboard and include quantities below 5 only");
    }

    private void salesCounts() {
        loginAdmin();
        open("/admin/dashboard");
        List<Map<String, ?>> sales = Data.allRows("/api/admin/sales", adminToken());
        double revenue = sales.stream()
                .mapToDouble(row -> ((Number) row.get("totalPrice")).doubleValue()).sum();
        assertEquals(sales.size(), number("dashboard-total-sales"));
        assertEquals(revenue, decimal("dashboard-total-revenue"), 0.01);
    }

    private void clientCounts() {
        loginAdmin();
        open("/admin/dashboard");
        List<Map<String, ?>> users = Data.allRows("/api/admin/users", adminToken());
        long active = users.stream().filter(row -> "ACTIVE".equals(row.get("status"))).count();
        long inactive = users.stream().filter(row -> "INACTIVE".equals(row.get("status"))).count();
        assertEquals(users.size(), number("dashboard-total-users"));
        assertEquals(active, number("dashboard-active-users"));
        assertEquals(inactive, number("dashboard-inactive-users"));
        assertFalse(users.stream().anyMatch(row -> "admin".equalsIgnoreCase(String.valueOf(row.get("username")))));
    }

    private void dashboardUpdatesAfterSale() {
        loginAdmin();
        Data.Plant plant = Data.plant(adminToken(), Data.unique("M1Sale"), 10, 5);
        open("/admin/dashboard");
        long salesBefore = number("dashboard-total-sales");
        double revenueBefore = decimal("dashboard-total-revenue");
        long lowBefore = number("dashboard-low-stock");

        Response sale = given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken())
                .contentType("application/json")
                .body(Map.of("plantId", plant.id(), "quantity", 2)).post("/api/admin/sales");
        assertEquals(201, sale.statusCode(), sale.asString());

        open("/admin/dashboard");
        assertEquals(salesBefore + 1, number("dashboard-total-sales"));
        assertEquals(revenueBefore + 20.0, decimal("dashboard-total-revenue"), 0.01);
        assertEquals(lowBefore + 1, number("dashboard-low-stock"));
    }

    private void activeNavigation() {
        loginAdmin();
        Map<String, String> routes = Map.of(
                "/admin/dashboard", "Dashboard",
                "/admin/categories", "Categories",
                "/admin/plants", "Plants",
                "/admin/sales", "Sales",
                "/admin/users", "Users");
        for (Map.Entry<String, String> route : routes.entrySet()) {
            open(route.getKey());
            By activeLink = By.cssSelector("a[href='" + route.getKey()
                    + "'][aria-current='page'], a[href='" + route.getKey() + "'].active");
            Boolean active = waitFor().until(d -> !d.findElements(activeLink).isEmpty());
            assertTrue(Boolean.TRUE.equals(active),
                    route.getValue() + " navigation item is not highlighted");
        }
    }

    private void guestAdminCategories() {
        open("/admin/categories");
        waitFor().until(d -> d.getCurrentUrl().contains("/admin/login"));
        assertTrue(driver.getCurrentUrl().contains("/admin/login"), driver.getCurrentUrl());
    }

    private void guestProtectedAdminPages() {
        for (String path : List.of("/admin/users", "/admin/sales/new", "/admin/plants/add")) {
            open(path);
            waitFor().until(d -> d.getCurrentUrl().contains("/admin/login"));
            assertTrue(driver.getCurrentUrl().contains("/admin/login"), driver.getCurrentUrl());
        }
    }

    private void guestClientPurchases() {
        open("/client/purchases");
        waitFor().until(d -> d.getCurrentUrl().contains("/client/login"));
        assertTrue(driver.getCurrentUrl().contains("/client/login"), driver.getCurrentUrl());
    }

    private void clientCannotOpenAdmin() {
        loginClient("user", "User@123");
        open("/admin/dashboard");
        waitFor().until(d -> d.getCurrentUrl().contains("/admin/login"));
        assertTrue(driver.getCurrentUrl().contains("/admin/login"), driver.getCurrentUrl());
    }

    private void clientRootRedirect() {
        open("/client");
        waitFor().until(d -> d.getCurrentUrl().endsWith("/client/plants"));
        assertTrue(driver.getCurrentUrl().endsWith("/client/plants"), driver.getCurrentUrl());
    }

    private void guestClientHeader() {
        Data.Category category = Data.category(Data.admin());
        int plantId = Data.post("/api/admin/plants", Data.admin(), Map.of(
                "name", Data.unique("M1Fern"), "price", 12.5,
                "quantity", 10, "categoryId", category.subId())).getInt("data.id");

        for (String path : List.of("/client/plants", "/client/plants/" + plantId, "/client/register")) {
            open(path);
            assertGuestHeader();
        }
    }

    private void loggedInClientHeader() {
        String username = "user";
        loginClient(username, "User@123");
        for (String path : List.of("/client/plants", "/client/purchases")) {
            open(path);
            waitFor().until(d -> !d.findElements(id("header-username")).isEmpty());
            List<String> links = headerLinks();
            assertEquals(username, value("header-username"));
            assertTrue(links.contains("My Purchases"), links.toString());
            List<String> buttons = driver.findElements(By.cssSelector("header button")).stream()
                    .filter(WebElement::isDisplayed).map(WebElement::getText)
                    .map(String::trim).filter(text -> !text.isEmpty()).toList();
            assertTrue(buttons.contains("Logout"), buttons.toString());
            assertFalse(links.contains("Login"), links.toString());
            assertFalse(links.contains("Register"), links.toString());
        }
    }

    private void timestampsUseColomboTime() {
        loginAdmin();
        Data.Plant plant = Data.plant(adminToken(), Data.unique("M1Date"), 10, 10);
        Response sale = given().baseUri(Data.BASE).header("Authorization", "Bearer " + adminToken())
                .contentType("application/json").body(Map.of("plantId", plant.id(), "quantity", 1))
                .post("/api/admin/sales");
        assertEquals(201, sale.statusCode(), sale.asString());
        String timestamp = sale.jsonPath().getString("data.soldDate");
        open("/admin/sales?search=" + plant.name());
        WebElement row = waitFor().until(d -> d.findElements(By.cssSelector("[data-testid='sales-table'] tbody tr"))
                .stream().filter(element -> element.findElement(By.cssSelector(".sale-plant"))
                        .getText().equals(plant.name())).findFirst().orElse(null));
        WebElement date = row.findElement(By.cssSelector(".sale-date"));
        Instant apiInstant = Instant.parse(timestamp).truncatedTo(ChronoUnit.MICROS);
        Instant displayedInstant = Instant.parse(date.getAttribute("title")).truncatedTo(ChronoUnit.MICROS);
        assertEquals(apiInstant, displayedInstant);
        String expected = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.UK)
                .withZone(ZoneId.of("Asia/Colombo")).format(Instant.parse(timestamp));
        assertEquals(expected, date.getText());
    }

    private void dashboardCardLinks() {
        loginAdmin();
        open("/admin/dashboard");
        Map<String, String> links = Map.of(
                "dashboard-link-categories", "/admin/categories",
                "dashboard-link-plants", "/admin/plants",
                "dashboard-link-sales", "/admin/sales",
                "dashboard-link-users", "/admin/users");
        links.forEach((testId, expectedPath) ->
                assertEquals(expectedPath, URI.create(visible(testId).getAttribute("href")).getPath(), testId));
    }

    private void assertGuestHeader() {
        List<String> links = headerLinks();
        assertTrue(links.contains("QA Training App"), links.toString());
        assertTrue(links.contains("Plants"), links.toString());
        assertTrue(links.contains("Login"), links.toString());
        assertTrue(links.contains("Register"), links.toString());
        assertFalse(links.contains("My Purchases"), links.toString());
        assertFalse(links.contains("Logout"), links.toString());
        assertTrue(driver.findElements(id("header-username")).isEmpty());
    }

    private void loginAdmin() {
        adminToken = Data.admin();
        open("/admin/login");
        type("login-username", "admin");
        type("login-password", "Admin@123");
        click("login-submit");
        waitFor().until(d -> d.getCurrentUrl().endsWith("/admin/dashboard"));
    }

    private void loginClient(String username, String password) {
        open("/client/login");
        type("login-username", username);
        type("login-password", password);
        click("login-submit");
        waitFor().until(d -> d.getCurrentUrl().endsWith("/client/plants"));
    }

    private List<String> headerLinks() {
        return driver.findElements(By.cssSelector("header a")).stream()
                .filter(WebElement::isDisplayed).map(WebElement::getText)
                .map(String::trim).filter(text -> !text.isEmpty()).toList();
    }

    private long number(String testId) {
        return Long.parseLong(value(testId).replace(",", "").trim());
    }

    private double decimal(String testId) {
        return Double.parseDouble(value(testId).replace(",", "").trim());
    }

    private String value(String testId) {
        return visible(testId).getText().trim();
    }

    private void open(String path) {
        driver.get(Data.BASE + path);
    }

    private void type(String testId, String text) {
        WebElement field = visible(testId);
        field.clear();
        field.sendKeys(text);
    }

    private void click(String testId) {
        visible(testId).click();
    }

    private WebElement visible(String testId) {
        return waitFor().until(d -> {
            WebElement element = d.findElement(id(testId));
            return element.isDisplayed() ? element : null;
        });
    }

    private WebDriverWait waitFor() {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));
        wait.ignoring(StaleElementReferenceException.class);
        return wait;
    }

    private By id(String testId) {
        return By.cssSelector("[data-testid='" + testId + "']");
    }

    private String adminToken() {
        if (adminToken == null) adminToken = Data.admin();
        return adminToken;
    }
}
