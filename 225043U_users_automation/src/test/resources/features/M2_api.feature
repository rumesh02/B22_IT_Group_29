Feature: M2 - User Management API

  @TC-031 @api
  Scenario: TC-031 Register a new Client with valid data
    When I execute API test case "TC-031"

  @TC-032 @api
  Scenario: TC-032 Registration cannot create an Admin account
    When I execute API test case "TC-032"

  @TC-033 @api
  Scenario: TC-033 Registration with a username already used in different letter case
    When I execute API test case "TC-033"

  @TC-034 @api
  Scenario: TC-034 Registration with an email already registered (different case)
    When I execute API test case "TC-034"

  @TC-035 @api
  Scenario: TC-035 Registration with the reserved Admin username
    When I execute API test case "TC-035"

  @TC-036 @api
  Scenario: TC-036 Registration with a 3-character username
    When I execute API test case "TC-036"

  @TC-037 @api
  Scenario: TC-037 Registration with invalid characters in the username
    When I execute API test case "TC-037"

  @TC-038 @api
  Scenario: TC-038 Registration with a password without an uppercase letter
    When I execute API test case "TC-038"

  @TC-039 @api
  Scenario: TC-039 Registration with Confirm Password not matching
    When I execute API test case "TC-039"

  @TC-041 @api
  Scenario: TC-041 List users search and status filter show Client accounts only
    When I execute API test case "TC-041"

  @TC-042 @api
  Scenario: TC-042 Deactivate an active Client
    When I execute API test case "TC-042"

  @TC-043 @api
  Scenario: TC-043 Deactivate a Client that is already inactive
    When I execute API test case "TC-043"

  @TC-044 @api
  Scenario: TC-044 Deactivated Client's existing token stops working
    When I execute API test case "TC-044"

  @TC-045 @api
  Scenario: TC-045 Admin account cannot be deactivated
    When I execute API test case "TC-045"

  @TC-165 @api
  Scenario: TC-165 My purchases contains only the logged-in Client's own purchases
    When I execute API test case "TC-165"
