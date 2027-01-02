Feature: M5 - Sales Management API

  @TC-124 @api
  Scenario: TC-124 Create a sale with valid data
    When I execute API test case "TC-124"

  @TC-125 @api
  Scenario: TC-125 Create a sale without a plant
    When I execute API test case "TC-125"

  @TC-126 @api
  Scenario: TC-126 Create a sale with quantity 0
    When I execute API test case "TC-126"

  @TC-127 @api
  Scenario: TC-127 Create a sale with a decimal quantity
    When I execute API test case "TC-127"

  @TC-128 @api
  Scenario: TC-128 Create a sale above the available stock
    When I execute API test case "TC-128"

  @TC-129 @api
  Scenario: TC-129 Create a sale for an out-of-stock plant
    When I execute API test case "TC-129"

  @TC-130 @api
  Scenario: TC-130 Create a sale for an unknown plant
    When I execute API test case "TC-130"

  @TC-131 @api
  Scenario: TC-131 List Admin sales and Client purchases newest first
    When I execute API test case "TC-131"

  @TC-132 @api
  Scenario: TC-132 Filter sales by customer type and search
    When I execute API test case "TC-132"

  @TC-133 @api
  Scenario: TC-133 Reject a date range where the start is after the end
    When I execute API test case "TC-133"

  @TC-134 @api
  Scenario: TC-134 A sale keeps its unit price after a plant price update
    When I execute API test case "TC-134"

  @TC-135 @api
  Scenario: TC-135 Deleting a sale restores stock
    When I execute API test case "TC-135"

  @TC-136 @api
  Scenario: TC-136 Deleting an unknown sale
    When I execute API test case "TC-136"

  @TC-138 @api
  Scenario: TC-138 Search sales by partial plant name without case sensitivity
    When I execute API test case "TC-138"

  @TC-159 @api
  Scenario: TC-159 A Client purchase appears in sales and reduces stock
    When I execute API test case "TC-159"
