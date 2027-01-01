Feature: M6 - Client Catalog and Purchases API

  @TC-040 @api
  Scenario: TC-040 Registration with an email without a valid domain
    When I execute API test case "TC-040"

  @TC-137 @api
  Scenario: TC-137 Deleting a Client purchase removes it
    When I execute API test case "TC-137"

  @TC-154 @api
  Scenario: TC-154 Guest catalog uses the default page size and sort
    When I execute API test case "TC-154"

  @TC-155 @api
  Scenario: TC-155 Stock status and exposed quantity rules
    When I execute API test case "TC-155"

  @TC-156 @api
  Scenario: TC-156 Catalog search and category filter
    When I execute API test case "TC-156"

  @TC-157 @api
  Scenario: TC-157 Catalog with page 0
    When I execute API test case "TC-157"

  @TC-158 @api
  Scenario: TC-158 Plant details for an id that does not exist
    When I execute API test case "TC-158"

  @TC-160 @api
  Scenario: TC-160 Purchase quantity above the available stock
    When I execute API test case "TC-160"

  @TC-161 @api
  Scenario: TC-161 Purchase of an out-of-stock plant
    When I execute API test case "TC-161"

  @TC-162 @api
  Scenario: TC-162 Purchase with quantity 0
    When I execute API test case "TC-162"

  @TC-163 @api
  Scenario: TC-163 Guest cannot purchase
    When I execute API test case "TC-163"

  @TC-164 @api
  Scenario: TC-164 Buy Plant page data shows the exact available stock
    When I execute API test case "TC-164"

  @TC-166 @api
  Scenario: TC-166 My purchases sorted by total price
    When I execute API test case "TC-166"

  @TC-167 @api
  Scenario: TC-167 Existing purchase keeps its unit price after a price change
    When I execute API test case "TC-167"

  @TC-168 @api
  Scenario: TC-168 Logged-in Client's account details
    When I execute API test case "TC-168"
