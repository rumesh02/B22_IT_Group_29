Feature: M3 - Category Management (API)

  @TC-061 @api
  Scenario: TC-061 Create a main category
    When I execute API test case "TC-061"

  @TC-062 @api
  Scenario: TC-062 Create a sub-category under a main category
    When I execute API test case "TC-062"

  @TC-063 @api
  Scenario: TC-063 Create a category with an empty name
    When I execute API test case "TC-063"

  @TC-064 @api
  Scenario: TC-064 Create a category with a 2-character name
    When I execute API test case "TC-064"

  @TC-065 @api
  Scenario: TC-065 Create a category with an 11-character name
    When I execute API test case "TC-065"

  @TC-066 @api
  Scenario: TC-066 Duplicate name under the same parent in different letter case
    When I execute API test case "TC-066"

  @TC-067 @api
  Scenario: TC-067 Same name under a different parent is allowed
    When I execute API test case "TC-067"

  @TC-068 @api
  Scenario: TC-068 Parent category is itself a sub-category
    When I execute API test case "TC-068"

  @TC-069 @api
  Scenario: TC-069 Update a category so that it is its own parent
    When I execute API test case "TC-069"

  @TC-070 @api
  Scenario: TC-070 Move a main category that has sub-categories under another category
    When I execute API test case "TC-070"

  @TC-071 @api
  Scenario: TC-071 Change a sub-category that has plants into a main category
    When I execute API test case "TC-071"

  @TC-072 @api
  Scenario: TC-072 Delete a category that has one sub-category
    When I execute API test case "TC-072"

  @TC-073 @api
  Scenario: TC-073 Delete a category that has two plants
    When I execute API test case "TC-073"

  @TC-074 @api
  Scenario: TC-074 Delete an unused category
    When I execute API test case "TC-074"

  @TC-075 @api
  Scenario: TC-075 List categories with search and sort
    When I execute API test case "TC-075"

  @TC-186 @api
  Scenario: TC-186 Plant pagination does not skip records
    When I execute API test case "TC-186"
