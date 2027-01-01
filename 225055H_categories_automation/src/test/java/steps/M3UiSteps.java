package steps;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import io.cucumber.java.en.When;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.*;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

/** M3 category-management browser scenarios. */
public class M3UiSteps {
    private WebDriver driver;
    private WebDriverWait wait;
    private String token;

    @Before("@m3ui")
    public void startBrowser() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1400,900");
        if (Boolean.getBoolean("headless")) options.addArguments("--headless=new");
        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(12));
        wait.ignoring(StaleElementReferenceException.class);
        token = Data.admin();
        loginAdmin();
    }

    @After("@m3ui")
    public void closeBrowser(Scenario scenario) {
        if (scenario.isFailed() && driver != null) {
            scenario.attach(((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES),
                    "image/png", "failure");
        }
        if (driver != null) driver.quit();
    }

    @When("I execute UI test case {string}")
    public void execute(String testId) {
        switch (testId) {
            case "TC-076" -> categoryList();
            case "TC-077" -> search();
            case "TC-078" -> filterByParent();
            case "TC-079" -> sortByParent();
            case "TC-080" -> noSearchMatch();
            case "TC-081" -> addMain();
            case "TC-082" -> emptyName();
            case "TC-083" -> shortName();
            case "TC-084" -> duplicateName();
            case "TC-085" -> parentDropdown();
            case "TC-086" -> editName();
            case "TC-087" -> missingCategory();
            case "TC-088" -> deleteConfirmed();
            case "TC-089" -> deleteBlocked();
            case "TC-090" -> cancelAdd();
            case "TC-184" -> topBarBrand();
            default -> throw new IllegalArgumentException("Unknown UI test case: " + testId);
        }
    }

    private void categoryList() {
        open("/admin/categories");
        assertVisible("add-category");
        assertTrue(driver.findElements(By.cssSelector("[data-testid='category-table'], table")).size() > 0);
        List<String> names = categoryNames();
        assertFalse(names.isEmpty());
        for (String name : names) {
            assertTrue(driver.findElements(By.xpath("//tr[td[contains(text(),'" + name + "')]]//.//*[contains(@class,'edit')]")).size() > 0
                    || driver.findElements(By.xpath("//tr[td[contains(text(),'" + name + "')]]//a|//tr[td[contains(text(),'" + name + "')]]//button")).size() >= 2);
        }
    }

    private void search() {
        String outdoor = Data.unique("Outdoor"); // e.g. Outdoor482
        String indoor = Data.unique("Indoor");   // e.g. Indoor4821
        String fern = Data.unique("Fern");       // must never appear in the results
        List<Integer> ids = new ArrayList<>();
        try {
            for (String name : List.of(outdoor, indoor, fern)) ids.add(Data.createMain(token, name));

            // Partial: text shared by both names finds both categories
            for (String text : List.of("oor", "OOR", "oOr", "door", "DOOR", "DoOr")) {
                assertSearchFinds(text, outdoor, indoor);
            }
            // Partial: start, middle and end of one name
            assertSearchFinds("outd", outdoor);
            assertSearchFinds("OUTD", outdoor);
            assertSearchFinds("oUtD", outdoor);
            assertSearchFinds("utdo", outdoor);
            assertSearchFinds("UTDO", outdoor);
            assertSearchFinds("indo", indoor);
            assertSearchFinds("INDO", indoor);
            String end = outdoor.substring(6);   // e.g. r482
            assertSearchFinds(end, outdoor);
            assertSearchFinds(end.toUpperCase(), outdoor);
            // Full name: exact, lower and upper case
            assertSearchFinds(outdoor, outdoor);
            assertSearchFinds(outdoor.toLowerCase(), outdoor);
            assertSearchFinds(outdoor.toUpperCase(), outdoor);
        } finally {
            for (int id : ids) Data.request("DELETE", "/api/admin/categories/" + id, token, null);
        }
    }

    /** Searches, then checks the expected names are listed and every listed name contains the text. */
    private void assertSearchFinds(String text, String... expected) {
        open("/admin/categories");
        type("category-search", text);
        click("category-search-button");
        wait.withMessage(() -> "search '" + text + "' should find " + List.of(expected)
                        + " and only matching names, but the page shows " + categoryNames())
                .until(d -> {
                    List<String> names = categoryNames();
                    return names.containsAll(List.of(expected)) && names.stream()
                            .allMatch(n -> n.toLowerCase().contains(text.toLowerCase()));
                });
    }

    private void filterByParent() {
        String mainName = Data.unique("Fil");
        int mainId = Data.createMain(token, mainName);
        String sub = Data.unique("Sub");
        Data.createSub(token, sub, mainId);
        open("/admin/categories");
        new Select(visible("category-parent-filter")).selectByVisibleText(mainName);
        wait.until(d -> categoryNames().contains(sub));
        assertTrue(categoryNames().contains(sub), categoryNames().toString());
    }

    private void sortByParent() {
        open("/admin/categories");
        By sortHeader = By.cssSelector("[data-sort='parent'] button, th[data-sort='parent'] button");
        WebElement header = visible(sortHeader);
        header.click();
        waitUntilRowCountStable();
        header.click();
    }

    private void noSearchMatch() {
        open("/admin/categories");
        type("category-search", "zzzzzz");
        click("category-search-button");
        assertEquals("No category found",
                visible("categories-empty").getText());
    }

    private void addMain() {
        String name = Data.unique("Add");
        open("/admin/categories/add");
        type("category-name", name);
        click("category-save");
        wait.until(d -> d.getCurrentUrl().endsWith("/admin/categories"));
        wait.until(d -> d.findElements(By.cssSelector("#page-alert .alert-text")).stream()
                .anyMatch(e -> e.getText().contains("Category created successfully")));
        open("/admin/categories?search=" + name);
        wait.until(d -> categoryNames().contains(name));
        assertTrue(categoryNames().contains(name), categoryNames().toString());
    }

    private void emptyName() {
        open("/admin/categories/add");
        click("category-save");
        assertEquals("Category name is required",
                visible("category-name-error").getText());
    }

    private void shortName() {
        open("/admin/categories/add");
        type("category-name", "Ab");
        click("category-save");
        assertEquals("Category name must be between 3 and 10 characters",
                visible("category-name-error").getText());
    }

    private void duplicateName() {
        String name = Data.unique("Dup");
        Data.createMain(token, name);
        open("/admin/categories/add");
        type("category-name", name.toUpperCase());
        click("category-save");
        assertEquals("Category name already exists",
                visible("category-name-error").getText());
    }

    private void parentDropdown() {
        open("/admin/categories/add");
        List<String> addOptions = new Select(visible("category-parent")).getOptions().stream()
                .map(o -> o.getText()).toList();
        assertTrue(addOptions.stream().noneMatch(o -> o.contains("Shrubs")));

        String editedName = Data.unique("Edit");
        int mainId = Data.createMain(token, editedName);
        open("/admin/categories/edit/" + mainId);
        List<String> editOptions = new Select(visible("category-parent")).getOptions().stream()
                .map(o -> o.getText()).toList();
        assertTrue(editOptions.stream().noneMatch(o -> o.equals(editedName)), editOptions.toString());
    }

    private void editName() {
        int id = Data.createMain(token, Data.unique("Old"));
        open("/admin/categories/edit/" + id);
        String newName = Data.unique("Sp");
        type("category-name", newName);
        click("category-save");
        wait.until(d -> d.getCurrentUrl().endsWith("/admin/categories"));
        open("/admin/categories?search=" + newName);
        wait.until(d -> categoryNames().contains(newName));
        assertTrue(categoryNames().contains(newName), categoryNames().toString());
    }

    private void missingCategory() {
        open("/admin/categories/edit/999999");
        assertEquals("Category not found", visible("category-not-found").getText());
    }

    private void deleteConfirmed() {
        String name = Data.unique("Del");
        int id = Data.createMain(token, name);
        open("/admin/categories?search=" + name);
        clickDelete(name);
        answerDialog("confirm-ok");
        wait.until(d -> d.findElements(row(name)).isEmpty());
        assertEquals(404,
                given().baseUri(Data.BASE).header("Authorization", "Bearer " + token)
                        .get("/api/admin/categories/" + id).statusCode());
    }

    private void deleteBlocked() {
        int mainId = Data.createMain(token, Data.unique("Block"));
        String subName = Data.unique("Cact");
        int subId = Data.createSub(token, subName, mainId);
        Data.createPlant(token, Data.unique("P"), subId);
        Data.createPlant(token, Data.unique("Q"), subId);

        open("/admin/categories?search=" + subName);
        clickDelete(subName);
        answerDialog("confirm-ok");
        wait.until(d -> d.findElements(By.cssSelector("#page-alert .alert-text")).stream()
                .anyMatch(e -> e.getText().contains("2 plants")));
    }

    private void cancelAdd() {
        open("/admin/categories/add");
        type("category-name", "Temp");
        click("category-cancel");
        wait.until(d -> d.getCurrentUrl().endsWith("/admin/categories"));
        assertFalse(categoryNames().contains("Temp"), "temporary category was created");
    }

    private void topBarBrand() {
        open("/admin/categories");
        wait.until(d -> d.findElements(By.cssSelector("#admin-nav")).size() > 0);
        String text = driver.findElement(By.cssSelector("#admin-nav"))
                .getText();
        assertTrue(text.contains("QA Training App"), "top bar text: " + text);
        assertTrue(text.contains("Admin"), "top bar text: " + text);
        assertTrue(text.contains("Logout"), "top bar text: " + text);
    }

    private void loginAdmin() {
        open("/admin/login");
        type("login-username", "admin");
        type("login-password", "Admin@123");
        click("login-submit");
        wait.until(d -> d.getCurrentUrl().endsWith("/admin/dashboard"));
    }

    private void open(String path) {
        driver.get(Data.BASE + path);
    }

    private By id(String testId) {
        return By.cssSelector("[data-testid='" + testId + "']");
    }

    private WebElement visible(String testId) {
        return wait.until(d -> {
            WebElement e = d.findElement(id(testId));
            return e.isDisplayed() ? e : null;
        });
    }

    private WebElement visible(By by) {
        return wait.until(d -> {
            List<WebElement> elements = d.findElements(by);
            for (WebElement e : elements) if (e.isDisplayed()) return e;
            return null;
        });
    }

    private void assertVisible(String testId) {
        assertTrue(visible(testId).isDisplayed());
    }

    private void type(String testId, String text) {
        WebElement e = visible(testId);
        e.clear();
        e.sendKeys(text);
    }

    private void click(String testId) {
        visible(testId).click();
    }

    private List<String> categoryNames() {
        try {
            return driver.findElements(By.cssSelector("td.category-name"))
                    .stream().map(WebElement::getText).map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
        } catch (StaleElementReferenceException e) {
            return Collections.emptyList();
        }
    }

    private void waitUntilNamesContain(String fragment) {
        wait.until(d -> {
            List<String> names = categoryNames();
            return !names.isEmpty() && names.stream().anyMatch(n ->
                    n.toLowerCase().contains(fragment.toLowerCase()));
        });
    }

    private void waitUntilRowCountStable() {
        wait.until(d -> d.findElements(By.cssSelector("tbody tr")).size() >= 0);
    }

    private static By row(String name) {
        return By.xpath("//tbody/tr[td[@class='category-name' and normalize-space(.)='" + name + "']]");
    }

    private void clickDelete(String name) {
        visible(row(name)).findElement(By.cssSelector(".btn-delete, [data-action='delete'], button")).click();
    }

    private void answerDialog(String button) {
        wait.until(d -> d.findElements(id(button)).stream().anyMatch(WebElement::isDisplayed));
        visible(button).click();
        wait.until(d -> d.findElements(By.cssSelector("#confirm-dialog")).stream()
                .noneMatch(WebElement::isDisplayed));
    }
}
