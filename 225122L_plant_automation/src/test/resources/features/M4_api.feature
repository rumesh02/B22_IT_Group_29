Feature: M4 - Plant Management (API)

  Background:
    Given an admin token, a main category and a sub-category

  @TC-91 @api
  Scenario: TC-91 Create plant with valid data
    When I create a new plant "Snake" with price 12.5 and quantity 10
    Then the response status is 201
    And the response message is "Plant created successfully"
    And the returned price is 12.50 and quantity is 10

  @TC-92 @api
  Scenario: TC-92 Name of only spaces
    When I create a plant with the exact name "   ", price 12.5 and quantity 10
    Then the response status is 400
    And the error for "name" is "Plant name is required"
    And no plant has been added

  @TC-93 @api
  Scenario: TC-93 2-character name
    When I create a plant with the exact name "Ab", price 12.5 and quantity 10
    Then the response status is 400
    And the error for "name" is "Plant name must be between 3 and 25 characters"
    And no plant has been added

  @TC-94 @api
  Scenario: TC-94 26-character name
    When I create a plant with the exact name "ABCDEFGHIJKLMNOPQRSTUVWXYZ", price 12.5 and quantity 10
    Then the response status is 400
    And the error for "name" is "Plant name must be between 3 and 25 characters"
    And no plant has been added

  @TC-95 @api
  Scenario: TC-95 Duplicate name in different letter case
    Given a plant named "Snake" exists
    When I create the same plant name in capital letters
    Then the response status is 409
    And the error for "name" is "Plant name already exists"
    And no plant has been added

  @TC-96 @api
  Scenario: TC-96 Price 0
    When I create a new plant "Snake" with price 0 and quantity 10
    Then the response status is 400
    And the error for "price" is "Price must be greater than 0"
    And no plant has been added

  @TC-97 @api
  Scenario: TC-97 Price above maximum
    When I create a new plant "Orchid" with price 10000.01 and quantity 10
    Then the response status is 400
    And the error for "price" is "Price cannot exceed 10000.00"
    And no plant has been added

  @TC-98 @api
  Scenario: TC-98 Price exactly at maximum
    When I create a new plant "Orchid" with price 10000.00 and quantity 1
    Then the response status is 201
    And the returned price is 10000.00 and quantity is 1

  @TC-99 @api
  Scenario: TC-99 Price with 3 decimal places
    When I create a new plant "Bonsai" with price 12.345 and quantity 10
    Then the response status is 400
    And the error for "price" is "Price can have at most 2 decimal places"
    And no plant has been added

  @TC-100 @api
  Scenario: TC-100 Negative quantity
    When I create a new plant "Bonsai" with price 12.50 and quantity -1
    Then the response status is 400
    And the error for "quantity" is "Quantity cannot be negative"
    And no plant has been added

  @TC-101 @api
  Scenario: TC-101 Plant under a main category
    When I create a plant under the main category
    Then the response status is 400
    And the error for "categoryId" is "Category must be a sub-category"
    And no plant has been added

  @TC-102 @api
  Scenario: TC-102 Search by partial name and filter by main category
    Given a plant named "Aloe" exists
    When I search plants by part of that name in upper and lower case within the main category
    Then the response status is 200
    And the response message is "Plants retrieved successfully"

  @TC-103 @api
  Scenario: TC-103 Update a plant
    Given a plant named "Aloe" exists
    When I update that plant with price 14.50 and quantity 20
    Then the response status is 200
    And the response message is "Plant updated successfully"
    And the returned price is 14.50 and quantity is 20
    And reading the plant again shows price 14.50 and quantity 20

  @TC-104 @api
  Scenario: TC-104 Delete a plant without sales
    Given a plant named "Orchid" exists
    When I delete that plant
    Then the response status is 200
    And the response message is "Plant deleted successfully"
    And the plant no longer exists

  @TC-105 @api
  Scenario: TC-105 Delete a plant with sales
    Given a plant named "Aloe" exists
    And that plant has one sale
    When I delete that plant
    Then the response status is 409
    And the response message is "Plant cannot be deleted because it has sales records."
    And the plant still exists

  @TC-106 @api
  Scenario: TC-106 Decimal quantity
    When I create a new plant "Lily" with price 9.99 and quantity 2.5
    Then the response status is 400
    And the error for "quantity" is "Quantity must be a whole number"
    And no plant has been added
