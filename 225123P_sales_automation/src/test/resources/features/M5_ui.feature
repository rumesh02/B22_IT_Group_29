Feature: M5 - Sales Management UI

  @TC-139 @m5ui
  Scenario: TC-139 Sales list columns and default order
    When I execute UI test case "TC-139"

  @TC-140 @m5ui
  Scenario: TC-140 Customer column distinguishes Admin and Client sales
    When I execute UI test case "TC-140"

  @TC-141 @m5ui
  Scenario: TC-141 Search sales by plant and customer
    When I execute UI test case "TC-141"

  @TC-142 @m5ui
  Scenario: TC-142 Filter sales by customer type
    When I execute UI test case "TC-142"

  @TC-143 @m5ui
  Scenario: TC-143 Filter sales by sold date and reject an invalid range
    When I execute UI test case "TC-143"

  @TC-144 @m5ui
  Scenario: TC-144 Sort sales by total price
    When I execute UI test case "TC-144"

  @TC-145 @m5ui
  Scenario: TC-145 Sales search with no matches
    When I execute UI test case "TC-145"

  @TC-146 @m5ui
  Scenario: TC-146 Deleting a sale restores stock
    When I execute UI test case "TC-146"

  @TC-147 @m5ui
  Scenario: TC-147 Sell Plant dropdown contains only in-stock plants
    When I execute UI test case "TC-147"

  @TC-148 @m5ui
  Scenario: TC-148 Complete a sale successfully
    When I execute UI test case "TC-148"

  @TC-149 @m5ui
  Scenario: TC-149 Reject a sale above stock
    When I execute UI test case "TC-149"

  @TC-150 @m5ui
  Scenario: TC-150 Reject a sale with quantity 0
    When I execute UI test case "TC-150"

  @TC-151 @m5ui
  Scenario: TC-151 Require a plant before selling
    When I execute UI test case "TC-151"

  @TC-152 @m5ui
  Scenario: TC-152 Reject a sale when stock changed after the form loaded
    When I execute UI test case "TC-152"

  @TC-153 @m5ui
  Scenario: TC-153 Cancel the Sell Plant form
    When I execute UI test case "TC-153"

  @TC-187 @m5ui
  Scenario: TC-187 Display Client purchase dates in Sri Lanka time
    When I execute UI test case "TC-187"
