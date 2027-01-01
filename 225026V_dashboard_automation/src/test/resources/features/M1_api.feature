Feature: M1 - Dashboard and common API behavior

  @TC-001 @api
  Scenario: TC-001 Health endpoint reports application and database status
    When I execute API test case "TC-001"

  @TC-002 @api
  Scenario: TC-002 Admin API requires authentication
    When I execute API test case "TC-002"

  @TC-003 @api
  Scenario: TC-003 Client token cannot access Admin APIs
    When I execute API test case "TC-003"

  @TC-004 @api
  Scenario: TC-004 Admin token cannot access Client APIs
    When I execute API test case "TC-004"

  @TC-005 @api
  Scenario: TC-005 Client API requires authentication
    When I execute API test case "TC-005"

  @TC-006 @api
  Scenario: TC-006 Admin API rejects an invalid token
    When I execute API test case "TC-006"

  @TC-007 @api
  Scenario: TC-007 Invalid token on a public Client API is treated as guest
    When I execute API test case "TC-007"

  @TC-008 @api
  Scenario: TC-008 Unknown API URL returns not found
    When I execute API test case "TC-008"

  @TC-009 @api
  Scenario: TC-009 Unsupported HTTP method returns method not allowed
    When I execute API test case "TC-009"

  @TC-010 @api
  Scenario: TC-010 Non-JSON request body is rejected
    When I execute API test case "TC-010"

  @TC-011 @api
  Scenario: TC-011 Malformed JSON request body is rejected
    When I execute API test case "TC-011"

  @TC-012 @api
  Scenario: TC-012 List size above the maximum is rejected
    When I execute API test case "TC-012"

  @TC-013 @api
  Scenario: TC-013 Invalid sortBy value is rejected
    When I execute API test case "TC-013"

  @TC-014 @api
  Scenario: TC-014 Invalid sortDir value is rejected
    When I execute API test case "TC-014"

  @TC-015 @api
  Scenario: TC-015 Dashboard summary counts match list APIs
    When I execute API test case "TC-015"
