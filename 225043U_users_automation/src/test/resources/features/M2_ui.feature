Feature: M2 - User Management UI

  @TC-046 @m2ui
  Scenario: TC-046 Register a new Client successfully
    When I execute UI test case "TC-046"

  @TC-047 @m2ui
  Scenario: TC-047 Register with all fields empty
    When I execute UI test case "TC-047"

  @TC-048 @m2ui
  Scenario: TC-048 Confirm Password does not match Password
    When I execute UI test case "TC-048"

  @TC-049 @m2ui
  Scenario: TC-049 Invalid email format is rejected
    When I execute UI test case "TC-049"

  @TC-050 @m2ui
  Scenario: TC-050 Username already taken (different letter case)
    When I execute UI test case "TC-050"

  @TC-051 @m2ui
  Scenario: TC-051 Weak password is rejected
    When I execute UI test case "TC-051"

  @TC-052 @m2ui
  Scenario: TC-052 Password fields mask their input and the login link works
    When I execute UI test case "TC-052"

  @TC-053 @m2ui
  Scenario: TC-053 Logged-in Client opens the Registration page
    When I execute UI test case "TC-053"

  @TC-054 @m2ui
  Scenario: TC-054 User list shows Client accounts only with status badges
    When I execute UI test case "TC-054"

  @TC-055 @m2ui
  Scenario: TC-055 Search users by username or email
    When I execute UI test case "TC-055"

  @TC-056 @m2ui
  Scenario: TC-056 Filter users by status
    When I execute UI test case "TC-056"

  @TC-057 @m2ui
  Scenario: TC-057 Deactivate a user with confirmation (cancel, then confirm)
    When I execute UI test case "TC-057"

  @TC-058 @m2ui
  Scenario: TC-058 Activate an inactive user without confirmation
    When I execute UI test case "TC-058"

  @TC-059 @m2ui
  Scenario: TC-059 Deactivation ends a logged-in Client's session
    When I execute UI test case "TC-059"

  @TC-060 @m2ui
  Scenario: TC-060 Sort users by Username and Registered Date
    When I execute UI test case "TC-060"
