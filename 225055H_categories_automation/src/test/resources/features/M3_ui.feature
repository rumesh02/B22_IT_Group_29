Feature: M3 - Category Management (UI)

  @TC-076 @m3ui
  Scenario: TC-076 Category list layout and default sort
    When I execute UI test case "TC-076"

  @TC-077 @m3ui
  Scenario: TC-077 Search categories by name
    When I execute UI test case "TC-077"

  @TC-078 @m3ui
  Scenario: TC-078 Filter categories by parent category
    When I execute UI test case "TC-078"

  @TC-079 @m3ui
  Scenario: TC-079 Sort by Parent category
    When I execute UI test case "TC-079"

  @TC-080 @m3ui
  Scenario: TC-080 Category search with no match
    When I execute UI test case "TC-080"

  @TC-081 @m3ui
  Scenario: TC-081 Add a main category successfully
    When I execute UI test case "TC-081"

  @TC-082 @m3ui
  Scenario: TC-082 Add a category with an empty name
    When I execute UI test case "TC-082"

  @TC-083 @m3ui
  Scenario: TC-083 Category name shorter than 3 characters
    When I execute UI test case "TC-083"

  @TC-084 @m3ui
  Scenario: TC-084 Duplicate category name under the same parent
    When I execute UI test case "TC-084"

  @TC-085 @m3ui
  Scenario: TC-085 Parent dropdown lists main categories only
    When I execute UI test case "TC-085"

  @TC-086 @m3ui
  Scenario: TC-086 Edit a category name
    When I execute UI test case "TC-086"

  @TC-087 @m3ui
  Scenario: TC-087 Edit page for a missing category
    When I execute UI test case "TC-087"

  @TC-088 @m3ui
  Scenario: TC-088 Delete a category with confirmation
    When I execute UI test case "TC-088"

  @TC-089 @m3ui
  Scenario: TC-089 Delete is blocked for categories in use
    When I execute UI test case "TC-089"

  @TC-090 @m3ui
  Scenario: TC-090 Cancel on the Add Category page
    When I execute UI test case "TC-090"

  @TC-184 @m3ui
  Scenario: TC-184 Admin top bar branding
    When I execute UI test case "TC-184"
