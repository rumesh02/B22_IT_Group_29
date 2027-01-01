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
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

/** M6 client catalog and purchase browser scenarios. */
public class M6UiSteps {

    private static final String PASSWORD = "Passw0rd1";
    private WebDriver driver;
    private WebDriver adminBrowser;
    private Identity client;

    @Before("@m6ui")
    public void startBrowser() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1400,900");
        if (Boolean.getBoolean("headless")) options.addArguments("--headless=new");
        driver = new ChromeDriver(options);
    }

    @After("@m6ui")
    public void closeBrowsers(Scenario scenario) {
        if (scenario.isFailed() && driver != null) {
            scenario.attach(((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES),
                    "image/png", "failure");
        }
        if (adminBrowser != null) adminBrowser.quit();
        if (driver != null) driver.quit();
    }

    @When("I execute UI test case {string}")
    public void execute(String testId) {
        switch (testId) {
            case "TC-169" -> catalogPagination();
            case "TC-170" -> stockBadges();
            case "TC-171" -> catalogSearchFilterSort();
            case "TC-172" -> noCatalogResults();
            case "TC-173" -> plantDetails();
            case "TC-174" -> missingPlantDetails();
            case "TC-175" -> guestBuyRedirect();
            case "TC-176" -> buyPageContent();
            case "TC-177" -> buyPageOutOfStock();
            case "TC-178" -> completePurchase();
            case "TC-179" -> purchaseAboveStock();
            case "TC-180" -> purchaseZeroQuantity();
            case "TC-181" -> purchasesAndEmptyState();
            case "TC-182" -> cancelPurchase();
            case "TC-183" -> catalogAfterBuyingLastUnits();
            default -> throw new IllegalArgumentException("Unknown UI test case: " + testId);
        }
    }

    private void catalogPagination() {
        String marker = Data.unique("M6Grid");
        List<Category> categories = new ArrayList<>();
        List<Plant> createdPlants = new ArrayList<>();
        try {
            Category category = createCategory();
            categories.add(category);
            for (int i = 0; i < 13; i++) {
                createdPlants.add(createPlant(marker + "P" + i, 10.25 + i, 10, category.subId()));
            }

            open(driver, "/client/plants");
            waitFor(driver).until(d -> cards(d).size() == 12);
            assertEquals(12, cards(driver).size());
            assertTrue(driver.findElements(testId("pagination")).stream()
                    .anyMatch(nav -> !nav.findElements(By.cssSelector("button[aria-label='Page 2']")).isEmpty()));
            WebElement pageTwo = visible(driver, "pagination")
                    .findElement(By.cssSelector("button[aria-label='Page 2']"));
            ((JavascriptExecutor) driver).executeScript(
                    "arguments[0].scrollIntoView({block: 'center'});", pageTwo);
            waitFor(driver).until(d -> {
                WebElement target = d.findElement(By.cssSelector(
                        "[data-testid='pagination'] button[aria-label='Page 2']"));
                return receivesNativeClick(d, target) ? target : null;
            });
            driver.findElement(By.cssSelector(
                    "[data-testid='pagination'] button[aria-label='Page 2']")).click();
            waitFor(driver).until(d -> !cards(d).isEmpty());
            assertFalse(cards(driver).isEmpty(), "page 2 should contain remaining catalog plants");
        } finally {
            cleanupUiTestData(createdPlants, categories, List.of());
        }
    }

    private void stockBadges() {
        String marker = Data.unique("M6Stock");
        int subId = createCategory().subId();
        Plant zero = createPlant(marker + "Zero", 8, 0, subId);
        Plant three = createPlant(marker + "Three", 8, 3, subId);
        Plant four = createPlant(marker + "Four", 8, 4, subId);
        Plant five = createPlant(marker + "Five", 8, 5, subId);

        openCatalogSearch(marker);
        assertBadge(zero.name(), "Out of Stock", "text-bg-danger", true);
        assertBadge(three.name(), "Only 3 left", "badge-orange", false);
        assertBadge(four.name(), "Only 4 left", "badge-orange", false);
        assertBadge(five.name(), "In Stock", "text-bg-success", false);
    }

    private void catalogSearchFilterSort() {
        Category category = createCategory();
        int outsideSub = createCategory().subId();
        String marker = Data.unique("M6Fern");
        Plant lower = createPlant(marker + "A", 15, 10, category.subId());
        Plant higher = createPlant(marker + "B", 35, 10, category.subId());
        Plant outside = createPlant(marker + "Outside", 90, 10, outsideSub);

        open(driver, "/client/plants");
        visible(driver, "catalog-search").sendKeys(marker.toLowerCase());
        new Select(element(driver, "catalog-category-filter"))
                .selectByValue(String.valueOf(category.mainId()));
        waitFor(driver).until(d -> cardNames(d).size() == 2
                && cardNames(d).contains(lower.name()) && cardNames(d).contains(higher.name())
                && !cardNames(d).contains(outside.name()));
        new Select(element(driver, "catalog-sort")).selectByValue("price-desc");

        waitFor(driver).until(d -> cardNames(d).equals(List.of(higher.name(), lower.name())));
        assertEquals(List.of(higher.name(), lower.name()), cardNames(driver));
        assertFalse(cardNames(driver).contains(outside.name()));
    }

    private void noCatalogResults() {
        String search = Data.unique("zzz");
        openCatalogSearch(search);
        assertEquals("No plants found", visible(driver, "catalog-empty").getText());
    }

    private void plantDetails() {
        Category category = categoryByName("Indoor", "Succulent");
        Plant plant = createPlant(Data.unique("M6Fern"), 12.5, 10, category.subId());
        open(driver, "/client/plants?search=" + plant.name());
        click(driver, "plant-grid", ".plant-name");
        waitFor(driver).until(d -> d.getCurrentUrl().matches(".*/client/plants/\\d+$"));

        assertEquals(plant.name(), visible(driver, "plant-name").getText());
        assertEquals("Indoor > Succulent", visible(driver, "plant-category").getText());
        assertEquals("12.50", visible(driver, "plant-price").getText());
        assertEquals("In Stock", visible(driver, "stock-badge").getText());
        assertTrue(visible(driver, "buy-button").isEnabled());
        click(driver, "back-to-catalog");
        waitFor(driver).until(d -> d.getCurrentUrl().contains("/client/plants"));
    }

    private void missingPlantDetails() {
        open(driver, "/client/plants/999999");
        assertEquals("Plant not found", visible(driver, "not-found-message").getText());
    }

    private void guestBuyRedirect() {
        Plant plant = createPlant(Data.unique("M6Guest"), 12.5, 10, createCategory().subId());
        openCatalogSearch(plant.name());
        WebElement card = plantCard(plant.name());
        card.findElement(By.cssSelector(".btn-buy")).click();
        waitFor(driver).until(d -> d.getCurrentUrl().contains("/client/login"));
        assertTrue(driver.getCurrentUrl().contains("/client/login"), driver.getCurrentUrl());
        visible(driver, "login-title");
        assertFalse(driver.getCurrentUrl().contains("/buy"));
    }

    private void buyPageContent() {
        Plant plant = createPlant(Data.unique("M6Fern"), 12.5, 10, createCategory().subId());
        loginClient(driver);
        openBuyPage(plant);

        assertEquals(plant.name(), visible(driver, "buy-plant-name").getText());
        assertEquals("12.50", visible(driver, "buy-unit-price").getText());
        assertEquals("10", visible(driver, "buy-available-stock").getText());
        assertEquals("1", visible(driver, "buy-quantity").getAttribute("value"));
        assertEquals("12.50", visible(driver, "buy-total-price").getText());
        type(driver, "buy-quantity", "3");
        waitFor(driver).until(d -> element(d, "buy-total-price").getText().equals("37.50"));
        assertEquals("37.50", visible(driver, "buy-total-price").getText());
    }

    private void buyPageOutOfStock() {
        Plant zero = createPlant(Data.unique("M6Zero"), 12.5, 0, createCategory().subId());
        loginClient(driver);
        openBuyPage(zero);

        assertTrue(visible(driver, "out-of-stock-message").isDisplayed());
        assertEquals("This plant is out of stock", visible(driver, "out-of-stock-message").getText().trim());
        assertFalse(element(driver, "confirm-purchase").isEnabled());
    }

    private void completePurchase() {
        client = new Identity("Test Client", "user@qatraining.local", "user");
        Plant plant = createPlant(Data.unique("M6Buy"), 12.5, 10, createCategory().subId());
        loginClient(driver);
        openBuyPage(plant);
        type(driver, "buy-quantity", "2");
        click(driver, "confirm-purchase");
        waitFor(driver).until(d -> d.getCurrentUrl().endsWith("/client/purchases"));
        assertEquals("Purchase completed successfully.", alert(driver, "page-alert"));
        WebElement purchase = purchaseRow(plant.name());
        assertEquals("2", purchase.findElement(By.cssSelector(".purchase-quantity")).getText());
        assertEquals("12.50", purchase.findElement(By.cssSelector(".purchase-unit-price")).getText());
        assertEquals("25.00", purchase.findElement(By.cssSelector(".purchase-total")).getText());

        int remaining = plantQuantity(plant.id());
        List<String> salesCustomers = adminSalesCustomers(client.username());
        assertAll("purchase creation results",
                () -> assertEquals(8, remaining, "plant stock was not decreased by 2"),
                () -> assertTrue(salesCustomers.contains(client.username()), salesCustomers.toString()));
    }

    private void purchaseAboveStock() {
        Plant plant = createPlant(Data.unique("M6Few"), 12.5, 3, createCategory().subId());
        loginClient(driver);
        openBuyPage(plant);
        type(driver, "buy-quantity", "4");
        click(driver, "confirm-purchase");

        assertEquals("Only 3 items available in stock",
                visible(driver, "buy-quantity-error").getText());
        assertEquals(3, plantQuantity(plant.id()), "rejected purchase changed stock");
        assertTrue(clientPurchases(clientToken()).stream()
                .noneMatch(row -> plant.name().equals(row.get("plantName"))));
    }

    private void purchaseZeroQuantity() {
        Plant plant = createPlant(Data.unique("M6ZeroQty"), 12.5, 10, createCategory().subId());
        loginClient(driver);
        openBuyPage(plant);
        type(driver, "buy-quantity", "0");
        click(driver, "confirm-purchase");

        assertEquals("Quantity must be greater than 0",
                visible(driver, "buy-quantity-error").getText());
        assertTrue(clientPurchases(clientToken()).stream()
                .noneMatch(row -> plant.name().equals(row.get("plantName"))));
    }

    private void purchasesAndEmptyState() {
        Identity other = newIdentity();
        List<Category> categories = new ArrayList<>();
        List<Plant> plants = new ArrayList<>();
        List<Integer> saleIds = new ArrayList<>();
        try {
            createClient(other);
            Category category = createCategory();
            categories.add(category);
            Plant plant = createPlant(Data.unique("M6Own"), 12.5, 10, category.subId());
            plants.add(plant);
            Category newerCategory = createCategory();
            categories.add(newerCategory);
            Plant newerPlant = createPlant(Data.unique("M6Own"), 15, 10, newerCategory.subId());
            plants.add(newerPlant);
            saleIds.add(Data.post("/api/client/purchases", clientToken(),
                    Map.of("plantId", plant.id(), "quantity", 2)).getInt("data.id"));
            saleIds.add(Data.post("/api/client/purchases", clientToken(),
                    Map.of("plantId", newerPlant.id(), "quantity", 1)).getInt("data.id"));

            loginClient(driver);
            open(driver, "/client/purchases");
            WebElement purchase = purchaseRow(plant.name());
            List<String> headers = driver.findElements(
                            By.cssSelector("[data-testid='purchases-table'] thead th"))
                    .stream().map(WebElement::getText).map(String::trim).toList();
            assertEquals(List.of("Plant", "Quantity", "Unit Price", "Total Price", "Purchase Date"), headers);
            List<String> ownerPurchases = purchaseNames(driver);
            List<String> ownerPurchaseDates = driver.findElements(By.cssSelector(
                            "[data-testid='purchases-table'] tbody .purchase-date"))
                    .stream().map(date -> date.getAttribute("title")).toList();
            List<String> sortedDates = ownerPurchaseDates.stream().sorted(Comparator.reverseOrder()).toList();
            assertEquals("2", purchase.findElement(By.cssSelector(".purchase-quantity")).getText());
            assertEquals("12.50", purchase.findElement(By.cssSelector(".purchase-unit-price")).getText());
            assertEquals("25.00", purchase.findElement(By.cssSelector(".purchase-total")).getText());
            boolean datesInColomboTime = driver.findElements(By.cssSelector(
                            "[data-testid='purchases-table'] tbody tr"))
                    .stream().allMatch(this::displayedPurchaseDateIsColomboTime);

            ((JavascriptExecutor) driver).executeScript("localStorage.removeItem('qa.client.session')");
            String secondClientLoginError = attemptLoginClient(driver, other);
            boolean secondClientEmpty = false;
            if (secondClientLoginError == null) {
                open(driver, "/client/purchases");
                waitFor(driver).until(d -> !d.findElements(testId("purchases-empty")).isEmpty()
                        || !purchaseNames(d).isEmpty());
                secondClientEmpty = driver.findElements(testId("purchases-empty")).stream()
                        .anyMatch(e -> e.getText().equals("You have not made any purchases yet."));
            }
            String loginError = secondClientLoginError;
            boolean emptyState = secondClientEmpty;
            assertAll("purchase ownership and display",
                    () -> {
                        assertTrue(ownerPurchases.size() >= 2, ownerPurchases.toString());
                        assertEquals(List.of(newerPlant.name(), plant.name()),
                                ownerPurchases.subList(0, 2));
                    },
                    () -> assertEquals(sortedDates, ownerPurchaseDates, "purchases should be newest first"),
                    () -> assertTrue(datesInColomboTime, "purchase dates should use Sri Lanka time"),
                    () -> {
                        assertNull(loginError, "a newly registered second Client could not log in");
                        assertTrue(emptyState, "a Client with no purchases should see the empty state");
                    });
        } finally {
            cleanupUiTestData(plants, categories, saleIds);
        }
    }

    private void cancelPurchase() {
        Plant plant = createPlant(Data.unique("M6Cancel"), 12.5, 10, createCategory().subId());
        loginClient(driver);
        open(driver, "/client/plants/" + plant.id());
        click(driver, "buy-button");
        waitFor(driver).until(d -> d.getCurrentUrl().endsWith("/client/plants/" + plant.id() + "/buy"));
        click(driver, "cancel-purchase");
        waitFor(driver).until(d -> d.getCurrentUrl().endsWith("/client/plants/" + plant.id()));
        assertEquals(plant.name(), visible(driver, "plant-name").getText());
        assertTrue(clientPurchases(clientToken()).stream()
                .noneMatch(row -> plant.name().equals(row.get("plantName"))));
    }

    private void catalogAfterBuyingLastUnits() {
        Plant plant = createPlant(Data.unique("M6Last"), 12.5, 3, createCategory().subId());
        loginClient(driver);
        openBuyPage(plant);
        type(driver, "buy-quantity", "3");
        click(driver, "confirm-purchase");
        waitFor(driver).until(d -> d.getCurrentUrl().endsWith("/client/purchases"));

        openCatalogSearch(plant.name());
        assertBadge(plant.name(), "Out of Stock", "text-bg-danger", true);
    }

    private Category createCategory() {
        String token = Data.admin();
        int mainId = Data.post("/api/admin/categories", token,
                Map.of("name", Data.unique("M6"))).getInt("data.id");
        int subId = Data.post("/api/admin/categories", token,
                Map.of("name", Data.unique("S6"), "parentId", mainId)).getInt("data.id");
        return new Category(mainId, subId);
    }

    private Category categoryByName(String mainName, String subName) {
        Response response = given().baseUri(Data.BASE).get("/api/client/public/categories");
        assertEquals(200, response.statusCode(), response.asString());
        List<Map<String, ?>> mains = response.jsonPath().getList("data");
        Integer mainId = null;
        for (Map<String, ?> main : mains) {
            if (!mainName.equals(main.get("name"))) continue;
            mainId = ((Number) main.get("id")).intValue();
            Object categories = main.get("subCategories");
            if (categories instanceof List<?> subs) {
                for (Object category : subs) {
                    if (!(category instanceof Map<?, ?> sub)) continue;
                    if (subName.equals(sub.get("name"))) {
                        return new Category(mainId, ((Number) sub.get("id")).intValue());
                    }
                }
            }
            break;
        }
        String token = Data.admin();
        if (mainId == null) {
            mainId = Data.post("/api/admin/categories", token, Map.of("name", mainName))
                    .getInt("data.id");
        }
        int subId = Data.post("/api/admin/categories", token,
                Map.of("name", subName, "parentId", mainId)).getInt("data.id");
        return new Category(mainId, subId);
    }

    private Plant createPlant(String name, double price, int quantity, int subCategoryId) {
        int id = Data.post("/api/admin/plants", Data.admin(), Map.of(
                "name", name,
                "price", price,
                "quantity", quantity,
                "categoryId", subCategoryId)).getInt("data.id");
        return new Plant(id, name);
    }

    private void cleanupUiTestData(List<Plant> plants, List<Category> categories, List<Integer> saleIds) {
        String token = Data.admin();
        for (int saleId : saleIds) {
            Response deleted = given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                    .delete("/api/admin/sales/" + saleId);
            assertEquals(200, deleted.statusCode(), deleted.asString());
        }
        for (Plant plant : plants) {
            Response deleted = given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                    .delete("/api/admin/plants/" + plant.id());
            assertEquals(200, deleted.statusCode(), deleted.asString());
        }
        for (int i = categories.size() - 1; i >= 0; i--) {
            Category category = categories.get(i);
            Response subDeleted = given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                    .delete("/api/admin/categories/" + category.subId());
            assertEquals(200, subDeleted.statusCode(), subDeleted.asString());
            Response mainDeleted = given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                    .delete("/api/admin/categories/" + category.mainId());
            assertEquals(200, mainDeleted.statusCode(), mainDeleted.asString());
        }
    }

    private boolean receivesNativeClick(WebDriver browser, WebElement target) {
        return Boolean.TRUE.equals(((JavascriptExecutor) browser).executeScript(
                "const el=arguments[0],r=el.getBoundingClientRect();" +
                        "if(r.top<0||r.bottom>window.innerHeight)return false;" +
                        "const top=document.elementFromPoint(r.left+r.width/2,r.top+r.height/2);" +
                        "return top===el||el.contains(top);", target));
    }

    private int plantQuantity(int id) {
        Response response = given().baseUri(Data.BASE)
                .header("Authorization", "Bearer " + Data.admin())
                .get("/api/admin/plants/" + id);
        assertEquals(200, response.statusCode(), response.asString());
        return response.jsonPath().getInt("data.quantity");
    }

    private List<String> adminSalesCustomers(String username) {
        if (adminBrowser == null) {
            ChromeOptions options = new ChromeOptions();
            options.addArguments("--window-size=1400,900");
            if (Boolean.getBoolean("headless")) options.addArguments("--headless=new");
            adminBrowser = new ChromeDriver(options);
        }
        open(adminBrowser, "/admin/login");
        type(adminBrowser, "login-username", "admin");
        type(adminBrowser, "login-password", "Admin@123");
        click(adminBrowser, "login-submit");
        waitFor(adminBrowser).until(d -> d.getCurrentUrl().endsWith("/admin/dashboard"));
        open(adminBrowser, "/admin/sales");
        visible(adminBrowser, "sales-table");
        type(adminBrowser, "sale-search", username);
        click(adminBrowser, "sale-search-button");
        waitFor(adminBrowser).until(d -> d.findElements(By.cssSelector(
                "[data-testid='sales-table'] tbody .customer-client")).stream()
                .anyMatch(customer -> username.equals(customer.getText())));
        return adminBrowser.findElements(By.cssSelector(
                        "[data-testid='sales-table'] tbody .customer-client"))
                .stream().map(WebElement::getText).toList();
    }

    private void createClient(Identity identity) {
        Data.post("/api/client/public/auth/register", null, Map.of(
                "fullName", identity.fullName(),
                "email", identity.email(),
                "username", identity.username(),
                "password", PASSWORD,
                "confirmPassword", PASSWORD));
    }

    private Identity newIdentity() {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        return new Identity("M6User" + suffix.substring(0, 8),
                "m6u" + suffix + "@test.com", "m6_" + suffix.substring(0, 12));
    }

    private String clientToken() {
        return Data.client();
    }

    private List<Map<String, ?>> clientPurchases(String token) {
        Response response = given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                .queryParam("size", 100).get("/api/client/purchases");
        assertEquals(200, response.statusCode(), response.asString());
        List<Map<String, ?>> purchases = response.jsonPath().getList("data.content");
        return purchases == null ? List.of() : purchases;
    }

    private void loginClient(WebDriver browser) {
        loginClient(browser, new Identity("Test Client", "user@qatraining.local", "user"));
    }

    private void loginClient(WebDriver browser, Identity identity) {
        String error = attemptLoginClient(browser, identity);
        assertNull(error, "Client login failed: " + error);
    }

    private String attemptLoginClient(WebDriver browser, Identity identity) {
        open(browser, "/client/login");
        type(browser, "login-username", identity.username());
        type(browser, "login-password",
                "user".equals(identity.username()) ? "User@123" : PASSWORD);
        click(browser, "login-submit");
        waitFor(browser).until(d -> d.getCurrentUrl().endsWith("/client/plants")
                || d.findElements(testId("login-alert")).stream()
                .anyMatch(alert -> !alert.getText().isBlank()));
        if (browser.getCurrentUrl().endsWith("/client/plants")) return null;
        return browser.findElements(testId("login-alert")).stream()
                .map(WebElement::getText).findFirst().orElse("Login did not redirect to the catalog");
    }

    private void openBuyPage(Plant plant) {
        open(driver, "/client/plants/" + plant.id() + "/buy");
        visible(driver, "buy-card");
    }

    private void openCatalogSearch(String search) {
        open(driver, "/client/plants?search=" + search);
        waitFor(driver).until(d -> !cards(d).isEmpty()
                || !d.findElements(testId("catalog-empty")).isEmpty());
    }

    private void assertBadge(String plantName, String label, String className, boolean disabled) {
        WebElement card = plantCard(plantName);
        WebElement badge = card.findElement(By.cssSelector(".stock-badge"));
        assertEquals(label, badge.getText());
        assertTrue(badge.getAttribute("class").contains(className), badge.getAttribute("class"));
        assertEquals(disabled, card.findElement(By.cssSelector(".btn-buy")).isEnabled() == false);
    }

    private WebElement plantCard(String plantName) {
        return waitFor(driver).until(d -> d.findElements(
                        By.cssSelector("[data-testid='plant-grid'] .plant-card"))
                .stream().filter(card -> plantName.equals(
                        card.findElement(By.cssSelector(".plant-name")).getText()))
                .findFirst().orElse(null));
    }

    private List<WebElement> cards(WebDriver browser) {
        return browser.findElements(By.cssSelector("[data-testid='plant-grid'] .plant-card"));
    }

    private List<String> cardNames(WebDriver browser) {
        return cards(browser).stream().map(card ->
                card.findElement(By.cssSelector(".plant-name")).getText()).toList();
    }

    private WebElement purchaseRow(String plantName) {
        String xpath = "//*[@data-testid='purchases-table']//tbody/tr[td[contains(@class,'purchase-plant') "
                + "and normalize-space(.)='" + plantName + "']]";
        return waitFor(driver).until(d -> {
            List<WebElement> rows = d.findElements(By.xpath(xpath));
            return rows.isEmpty() ? null : rows.get(0);
        });
    }

    private List<String> purchaseNames(WebDriver browser) {
        return browser.findElements(By.cssSelector(
                        "[data-testid='purchases-table'] tbody .purchase-plant"))
                .stream().map(WebElement::getText).toList();
    }

    private boolean displayedPurchaseDateIsColomboTime(WebElement row) {
        WebElement date = row.findElement(By.cssSelector(".purchase-date"));
        Instant instant = Instant.parse(date.getAttribute("title"));
        String expected = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.UK)
                .withZone(ZoneId.of("Asia/Colombo")).format(instant);
        return expected.equals(date.getText());
    }

    private String alert(WebDriver browser, String containerTestId) {
        return visible(browser, containerTestId).findElement(By.cssSelector(".alert-text")).getText();
    }

    private void open(WebDriver browser, String path) {
        browser.get(Data.BASE + path);
    }

    private void type(WebDriver browser, String testId, String text) {
        WebElement input = visible(browser, testId);
        input.clear();
        input.sendKeys(text);
    }

    private void click(WebDriver browser, String testId) {
        visible(browser, testId).click();
    }

    private void click(WebDriver browser, String containerTestId, String selector) {
        visible(browser, containerTestId).findElement(By.cssSelector(selector)).click();
    }

    private WebElement element(WebDriver browser, String testId) {
        return browser.findElement(testId(testId));
    }

    private WebElement visible(WebDriver browser, String testId) {
        return waitFor(browser).until(d -> {
            WebElement found = d.findElement(testId(testId));
            return found.isDisplayed() ? found : null;
        });
    }

    private WebDriverWait waitFor(WebDriver browser) {
        WebDriverWait wait = new WebDriverWait(browser, Duration.ofSeconds(15));
        wait.ignoring(StaleElementReferenceException.class);
        return wait;
    }

    private By testId(String value) {
        return By.cssSelector("[data-testid='" + value + "']");
    }

    private record Identity(String fullName, String email, String username) { }
    private record Category(int mainId, int subId) { }
    private record Plant(int id, String name) { }
}
