package steps;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import io.cucumber.java.en.When;
import io.restassured.response.Response;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.*;

/** M2 user-management browser scenarios. */
public class M2UiSteps {

    private static final String PASSWORD = "Passw0rd1";
    private WebDriver driver;
    private WebDriver adminBrowser;
    private Identity identity;
    private Identity secondIdentity;

    @Before("@m2ui")
    public void startBrowser() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1400,1050");
        if (Boolean.getBoolean("headless")) options.addArguments("--headless=new");
        driver = new ChromeDriver(options);
    }

    @After("@m2ui")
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
            case "TC-046" -> registerSuccessfully();
            case "TC-047" -> emptyRegistration();
            case "TC-048" -> mismatchedConfirmation();
            case "TC-049" -> invalidEmail();
            case "TC-050" -> duplicateUsername();
            case "TC-051" -> weakPassword();
            case "TC-052" -> passwordMaskAndLoginLink();
            case "TC-053" -> loggedInClientRegistrationPage();
            case "TC-054" -> userListAndStatuses();
            case "TC-055" -> searchUsers();
            case "TC-056" -> filterStatuses();
            case "TC-057" -> deactivateWithConfirmation();
            case "TC-058" -> activateWithoutConfirmation();
            case "TC-059" -> deactivationEndsSession();
            case "TC-060" -> sortUsers();
            default -> throw new IllegalArgumentException("Unknown UI test case: " + testId);
        }
    }

    private void registerSuccessfully() {
        identity = newIdentity();
        registerClientViaUi(driver, identity);
        assertEquals("Registration successful. Please log in.", alert(driver, "login-alert"));
        assertNull(((JavascriptExecutor) driver).executeScript("return localStorage.getItem('qa.client.session')"),
                "registration must not log the client in");
    }

    private void emptyRegistration() {
        open(driver, "/client/register");
        click(driver, "register-submit");
        assertFieldError(driver, "register-full-name-error", "Full name is required");
        assertFieldError(driver, "register-email-error", "Email is required");
        assertFieldError(driver, "register-username-error", "Username is required");
        assertFieldError(driver, "register-password-error", "Password is required");
        assertFieldError(driver, "register-confirm-password-error", "Please confirm your password");
    }

    private void mismatchedConfirmation() {
        identity = newIdentity();
        open(driver, "/client/register");
        fillRegistration(driver, identity, "Passw0rd2");
        click(driver, "register-submit");
        assertFieldError(driver, "register-confirm-password-error", "Passwords do not match");
        assertUserDoesNotExist(identity);
    }

    private void invalidEmail() {
        identity = newIdentity();
        open(driver, "/client/register");
        fillRegistration(driver, identity, PASSWORD);
        type(driver, "register-email", "john@domain");
        click(driver, "register-submit");
        assertFieldError(driver, "register-email-error", "Please enter a valid email address");
    }

    private void duplicateUsername() {
        identity = newIdentity();
        createClient(identity);
        Identity duplicate = new Identity(identity.fullName(), newEmail(),
                identity.username().toUpperCase());
        open(driver, "/client/register");
        fillRegistration(driver, duplicate, PASSWORD);
        click(driver, "register-submit");
        assertFieldError(driver, "register-username-error", "Username is already taken");
        assertEquals(1, countClients(identity.username()),
                "the duplicate registration must not create another account");
    }

    private void weakPassword() {
        identity = newIdentity();
        open(driver, "/client/register");
        fillRegistration(driver, identity, "password1");
        type(driver, "register-password", "password1");
        click(driver, "register-submit");
        assertFieldError(driver, "register-password-error",
                "Password must contain at least one uppercase letter, one lowercase letter and one number");
    }

    private void passwordMaskAndLoginLink() {
        open(driver, "/client/register");
        type(driver, "register-password", PASSWORD);
        type(driver, "register-confirm-password", PASSWORD);
        assertEquals("password", element(driver, "register-password").getAttribute("type"));
        assertEquals("password", element(driver, "register-confirm-password").getAttribute("type"));
        click(driver, "login-link");
        waitFor(driver).until(d -> d.getCurrentUrl().endsWith("/client/login"));
        assertTrue(driver.getCurrentUrl().endsWith("/client/login"));
    }

    private void loggedInClientRegistrationPage() {
        loginClient(driver, "user", "User@123");
        open(driver, "/client/register");
        waitFor(driver).until(d -> d.getCurrentUrl().endsWith("/client/plants"));
        assertTrue(driver.getCurrentUrl().endsWith("/client/plants"), driver.getCurrentUrl());
    }

    private void userListAndStatuses() {
        identity = newIdentity();
        secondIdentity = newIdentity();
        createClient(identity);
        int inactiveId = createClient(secondIdentity);
        assertEquals(200, deactivate(inactiveId).statusCode());
        openAdminUsers(driver);

        List<String> headers = driver.findElements(
                        By.cssSelector("[data-testid='users-table'] thead th"))
                .stream().map(WebElement::getText).map(String::trim).toList();
        assertEquals(List.of("Username", "Full Name", "Email", "Registered Date", "Status", "Action"), headers);
        assertFalse(usernames(driver).contains("admin"), "Admin must not be listed");

        WebElement active = userRow(driver, identity.username());
        WebElement inactive = userRow(driver, secondIdentity.username());
        assertTrue(active.findElement(By.cssSelector(".user-status .status-active"))
                .getText().equals("Active"));
        assertTrue(inactive.findElement(By.cssSelector(".user-status .status-inactive"))
                .getText().equals("Inactive"));
        assertDatesSorted(driver, false);
    }

    private void searchUsers() {
        identity = newIdentity();
        createClient(identity);
        openAdminUsers(driver);

        search(driver, "M2_UI");
        waitFor(driver).until(d -> usernames(d).stream().allMatch(name ->
                name.toLowerCase().contains("m2_ui")) && usernames(d).contains(identity.username()));
        List<String> usernameSearch = usernames(driver);
        search(driver, identity.email().substring(0, identity.email().indexOf('@')));
        waitFor(driver).until(d -> usernames(d).equals(List.of(identity.username())));
        List<String> emailSearch = usernames(driver);
        search(driver, Data.unique("zzzz"));
        waitFor(driver).until(d -> emptyMessage(driver).equals("No users found"));
        assertTrue(usernameSearch.contains(identity.username()), usernameSearch.toString());
        assertTrue(emailSearch.contains(identity.username()), emailSearch.toString());
        assertEquals("No users found", emptyMessage(driver));
    }

    private void filterStatuses() {
        identity = newIdentity();
        secondIdentity = newIdentity();
        createClient(identity);
        int inactiveId = createClient(secondIdentity);
        assertEquals(200, deactivate(inactiveId).statusCode());
        openAdminUsers(driver);

        new Select(element(driver, "user-status-filter")).selectByValue("INACTIVE");
        waitFor(driver).until(d -> hasOnlyStatus(d, "Inactive")
                && usernames(d).contains(secondIdentity.username()));
        List<String> inactiveUsers = usernames(driver);
        assertTrue(inactiveUsers.contains(secondIdentity.username()), inactiveUsers.toString());
        assertFalse(inactiveUsers.contains(identity.username()), inactiveUsers.toString());
        assertAllStatuses(driver, "Inactive");

        new Select(element(driver, "user-status-filter")).selectByValue("ACTIVE");
        waitFor(driver).until(d -> hasOnlyStatus(d, "Active")
                && usernames(d).contains(identity.username()));
        List<String> activeUsers = usernames(driver);
        assertTrue(activeUsers.contains(identity.username()), activeUsers.toString());
        assertFalse(activeUsers.contains(secondIdentity.username()), activeUsers.toString());
        assertAllStatuses(driver, "Active");

        new Select(element(driver, "user-status-filter")).selectByValue("ALL");
        waitFor(driver).until(d -> usernames(d).contains(identity.username())
                && usernames(d).contains(secondIdentity.username()));
        List<String> allUsers = usernames(driver);
        assertTrue(allUsers.contains(identity.username()), allUsers.toString());
        assertTrue(allUsers.contains(secondIdentity.username()), allUsers.toString());
    }

    private void deactivateWithConfirmation() {
        identity = newIdentity();
        createClient(identity);
        openAdminUsers(driver);
        WebElement row = userRow(driver, identity.username());
        row.findElement(By.cssSelector(".btn-deactivate")).click();

        assertEquals("Are you sure you want to deactivate " + identity.username() + "?",
                visible(driver, "confirm-message").getText());
        click(driver, "confirm-cancel");
        waitFor(driver).until(d -> d.findElements(testId("confirm-dialog")).stream()
                .noneMatch(WebElement::isDisplayed));
        assertEquals("ACTIVE", currentStatus(identity.username()));

        userRow(driver, identity.username()).findElement(By.cssSelector(".btn-deactivate")).click();
        visible(driver, "confirm-dialog");
        click(driver, "confirm-ok");
        waitFor(driver).until(d -> alert(d, "page-alert").equals("User deactivated successfully.")
                && currentStatus(identity.username()).equals("INACTIVE"));
        assertEquals("INACTIVE", currentStatus(identity.username()));
    }

    private void activateWithoutConfirmation() {
        identity = newIdentity();
        int userId = createClient(identity);
        assertEquals(200, deactivate(userId).statusCode());
        openAdminUsers(driver);
        userRow(driver, identity.username()).findElement(By.cssSelector(".btn-activate")).click();
        waitFor(driver).until(d -> alert(d, "page-alert").equals("User activated successfully.")
                && currentStatus(identity.username()).equals("ACTIVE"));
        assertTrue(driver.findElements(testId("confirm-dialog")).isEmpty(),
                "activation must not show a confirmation prompt");
        assertEquals("ACTIVE", currentStatus(identity.username()));
    }

    private void deactivationEndsSession() {
        identity = newIdentity();
        registerClientViaUi(driver, identity);
        int userId = findClientId(identity.username());
        loginClient(driver, identity);
        open(driver, "/client/plants");

        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1400,1050");
        if (Boolean.getBoolean("headless")) options.addArguments("--headless=new");
        adminBrowser = new ChromeDriver(options);
        loginAdmin(adminBrowser);
        assertEquals(200, deactivate(userId).statusCode());

        driver.navigate().refresh();
        waitFor(driver).until(d -> d.getCurrentUrl().contains("/client/login"));
        assertEquals("Your account is inactive. Please contact support.", alert(driver, "login-alert"));
    }

    private void sortUsers() {
        identity = newIdentity();
        secondIdentity = newIdentity();
        Identity thirdIdentity = newIdentity();
        createClient(identity);
        createClient(secondIdentity);
        createClient(thirdIdentity);
        openAdminUsers(driver);

        assertDatesSorted(driver, false);
        WebElement table = element(driver, "users-table");
        table.findElement(By.cssSelector("th[data-sort='username'] button")).click();
        waitFor(driver).until(d -> d.findElement(By.cssSelector(
                "[data-testid='users-table'] th[data-sort='username']")).getAttribute("aria-sort")
                .equals("ascending"));
        waitFor(driver).until(d -> isUsernamesSorted(d, false));
        assertUsernamesSorted(driver, false);

        driver.findElement(By.cssSelector(
                "[data-testid='users-table'] th[data-sort='username'] button")).click();
        waitFor(driver).until(d -> d.findElement(By.cssSelector(
                "[data-testid='users-table'] th[data-sort='username']")).getAttribute("aria-sort")
                .equals("descending"));
        waitFor(driver).until(d -> isUsernamesSorted(d, true));
        assertUsernamesSorted(driver, true);

        driver.findElement(By.cssSelector(
                "[data-testid='users-table'] th[data-sort='registeredDate'] button")).click();
        waitFor(driver).until(d -> d.findElement(By.cssSelector(
                "[data-testid='users-table'] th[data-sort='registeredDate']")).getAttribute("aria-sort")
                .equals("ascending"));
        waitFor(driver).until(d -> areDatesSorted(d, true));
        assertDatesSorted(driver, true);
    }

    private void openAdminUsers(WebDriver browser) {
        loginAdmin(browser);
        open(browser, "/admin/users");
        visible(browser, "users-table");
        waitFor(browser).until(d -> d.findElements(
                By.cssSelector("[data-testid='users-table'] tbody tr")).size() > 0);
    }

    private void loginAdmin(WebDriver browser) {
        open(browser, "/admin/login");
        type(browser, "login-username", "admin");
        type(browser, "login-password", "Admin@123");
        click(browser, "login-submit");
        waitFor(browser).until(d -> d.getCurrentUrl().endsWith("/admin/dashboard"));
    }

    private void loginClient(WebDriver browser, Identity account) {
        loginClient(browser, account.username(), PASSWORD);
    }

    private void loginClient(WebDriver browser, String username, String password) {
        open(browser, "/client/login");
        type(browser, "login-username", username);
        type(browser, "login-password", password);
        click(browser, "login-submit");
        waitFor(browser).until(d -> d.getCurrentUrl().endsWith("/client/plants"));
    }

    private void registerClientViaUi(WebDriver browser, Identity account) {
        open(browser, "/client/register");
        fillRegistration(browser, account, PASSWORD);
        click(browser, "register-submit");
        waitFor(browser).until(d -> d.getCurrentUrl().endsWith("/client/login"));
    }

    private void fillRegistration(WebDriver browser, Identity account, String password) {
        type(browser, "register-full-name", account.fullName());
        type(browser, "register-email", account.email());
        type(browser, "register-username", account.username());
        type(browser, "register-password", PASSWORD);
        type(browser, "register-confirm-password", password);
    }

    private int createClient(Identity account) {
        return Data.post("/api/client/public/auth/register", null, Map.of(
                "fullName", account.fullName(),
                "email", account.email(),
                "username", account.username(),
                "password", PASSWORD,
                "confirmPassword", PASSWORD)).getInt("data.id");
    }

    private int findClientId(String username) {
        Response result = given().baseUri(Data.BASE).header("Authorization", "Bearer " + Data.admin())
                .queryParam("search", username).queryParam("size", 100).get("/api/admin/users");
        assertEquals(200, result.statusCode(), result.asString());
        List<Map<String, Object>> users = result.jsonPath().getList("data.content");
        return users.stream()
                .filter(u -> username.equals(u.get("username")))
                .map(u -> ((Number) u.get("id")).intValue())
                .findFirst()
                .orElseThrow(() -> new AssertionError("Registered client not found: " + username));
    }

    private int countClients(String search) {
        Response result = given().baseUri(Data.BASE).header("Authorization", "Bearer " + Data.admin())
                .queryParam("search", search).queryParam("size", 100).get("/api/admin/users");
        assertEquals(200, result.statusCode(), result.asString());
        List<String> names = result.jsonPath().getList("data.content.username");
        return names == null ? 0 : (int) names.stream().filter(search::equalsIgnoreCase).count();
    }

    private void assertUserDoesNotExist(Identity account) {
        assertEquals(0, countClients(account.username()), "invalid registration created an account");
    }

    private Response deactivate(int id) {
        return given().baseUri(Data.BASE).header("Authorization", "Bearer " + Data.admin())
                .patch("/api/admin/users/" + id + "/deactivate");
    }

    private void search(WebDriver browser, String query) {
        WebElement input = element(browser, "user-search");
        input.clear();
        input.sendKeys(query);
        click(browser, "user-search-button");
    }

    private List<String> usernames(WebDriver browser) {
        return browser.findElements(By.cssSelector(
                        "[data-testid='users-table'] tbody td.user-username"))
                .stream().map(WebElement::getText).toList();
    }

    private String emptyMessage(WebDriver browser) {
        return browser.findElements(By.cssSelector(
                        "[data-testid='users-table'] tbody [data-testid='users-empty']"))
                .stream().findFirst().map(WebElement::getText).orElse("");
    }

    private WebElement userRow(WebDriver browser, String username) {
        String xpath = "//*[@data-testid='users-table']//tbody/tr[td[contains(@class,'user-username') "
                + "and normalize-space(.)='" + username + "']]";
        return waitFor(browser).until(d -> {
            List<WebElement> rows = d.findElements(By.xpath(xpath));
            return rows.isEmpty() ? null : rows.get(0);
        });
    }

    private String currentStatus(String username) {
        WebElement row = userRow(driver, username);
        return row.findElement(By.cssSelector(".user-status span")).getText().toUpperCase();
    }

    private void assertAllStatuses(WebDriver browser, String expected) {
        List<String> statuses = browser.findElements(By.cssSelector(
                        "[data-testid='users-table'] tbody .user-status span"))
                .stream().map(WebElement::getText).toList();
        assertFalse(statuses.isEmpty(), "user table is empty");
        assertTrue(statuses.stream().allMatch(expected::equals), statuses.toString());
    }

    private boolean hasOnlyStatus(WebDriver browser, String expected) {
        List<String> statuses = browser.findElements(By.cssSelector(
                        "[data-testid='users-table'] tbody .user-status span"))
                .stream().map(WebElement::getText).toList();
        return !statuses.isEmpty() && statuses.stream().allMatch(expected::equals);
    }

    private void assertUsernamesSorted(WebDriver browser, boolean descending) {
        List<String> actual = usernames(browser);
        List<String> expected = new ArrayList<>(actual);
        expected.sort(String.CASE_INSENSITIVE_ORDER);
        if (descending) expected.sort(String.CASE_INSENSITIVE_ORDER.reversed());
        assertEquals(expected, actual, "username order");
    }

    private boolean isUsernamesSorted(WebDriver browser, boolean descending) {
        List<String> actual = usernames(browser);
        List<String> expected = new ArrayList<>(actual);
        expected.sort(String.CASE_INSENSITIVE_ORDER);
        if (descending) expected.sort(String.CASE_INSENSITIVE_ORDER.reversed());
        return !actual.isEmpty() && expected.equals(actual);
    }

    private void assertDatesSorted(WebDriver browser, boolean ascending) {
        assertTrue(areDatesSorted(browser, ascending), "registered-date order");
    }

    private boolean areDatesSorted(WebDriver browser, boolean ascending) {
        List<Instant> actual = browser.findElements(By.cssSelector(
                        "[data-testid='users-table'] tbody .user-registered"))
                .stream().map(e -> Instant.parse(e.getAttribute("title"))).toList();
        List<Instant> expected = new ArrayList<>(actual);
        expected.sort(ascending ? Comparator.naturalOrder() : Comparator.reverseOrder());
        return !actual.isEmpty() && expected.equals(actual);
    }

    private String alert(WebDriver browser, String containerTestId) {
        return visible(browser, containerTestId).findElement(By.cssSelector(".alert-text")).getText();
    }

    private void assertFieldError(WebDriver browser, String testId, String expected) {
        assertEquals(expected, visible(browser, testId).getText());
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
        WebElement target = visible(browser, testId);
        ((JavascriptExecutor) browser).executeScript("arguments[0].scrollIntoView({block:'center'});", target);
        try {
            target.click();
        } catch (ElementClickInterceptedException ignored) {
            ((JavascriptExecutor) browser).executeScript("arguments[0].click();", target);
        }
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

    private Identity newIdentity() {
        return new Identity(Data.unique("M2UI"), newEmail(), Data.unique("m2_ui"));
    }

    private String newEmail() {
        return Data.unique("m2ui") + "@test.com";
    }

    private record Identity(String fullName, String email, String username) { }
}
