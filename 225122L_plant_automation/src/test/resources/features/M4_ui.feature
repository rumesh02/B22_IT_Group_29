Feature: M4 - Plant Management (UI)

  Background:
    Given the admin is on the web with a new main and sub-category

  @TC-107 @m4ui
  Scenario: TC-107 Plant list columns and actions
    Then the plant list shows the details and actions of each plant in name order

  @TC-108 @m4ui
  Scenario: TC-108 Low badge only below 5
    Then only plants with quantity below 5 show the Low badge

  @TC-109 @m4ui
  Scenario: TC-109 Search with no match
    Then searching for "zzzzzz" shows the empty message

  @TC-110 @m4ui
  Scenario: TC-110 Partial name search ignores case
    Then searching by part of a name ignores letter case

  @TC-111 @m4ui
  Scenario: TC-111 Filter by category
    Then filtering by main category and then sub-category shows the right plants

  @TC-112 @m4ui
  Scenario: TC-112 Sort by price
    Then sorting by price works ascending and descending

  @TC-113 @m4ui
  Scenario: TC-113 Add a valid plant
    Then adding a valid plant saves it and shows it in the list

  @TC-114 @m4ui
  Scenario: TC-114 All fields empty
    Then saving an empty form shows all the required messages

  @TC-115 @m4ui
  Scenario: TC-115 Name is trimmed
    Then spaces around the plant name are removed when saved

  @TC-116 @m4ui
  Scenario: TC-116 Price above maximum
    Then a price above the maximum is rejected

  @TC-117 @m4ui
  Scenario: TC-117 Dropdown lists sub-categories only
    Then the category dropdown lists only sub-categories

  @TC-118 @m4ui
  Scenario: TC-118 Edit a plant
    Then editing a plant saves the new price and quantity

  @TC-119 @m4ui
  Scenario: TC-119 Edit a missing plant
    Then the edit page of a missing plant shows "Plant not found"

  @TC-120 @m4ui
  Scenario: TC-120 Delete with confirmation
    Then delete can be cancelled and then confirmed

  @TC-121 @m4ui
  Scenario: TC-121 Delete plant with sales
    Then a plant with sales cannot be deleted

  @TC-122 @m4ui
  Scenario: TC-122 Duplicate name
    Then a duplicate name in different letter case is rejected

  @TC-123 @m4ui
  Scenario: TC-123 Cancel on Add Plant
    Then cancel returns to the list without creating a plant
