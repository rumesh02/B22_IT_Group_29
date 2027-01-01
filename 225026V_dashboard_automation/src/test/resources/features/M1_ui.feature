Feature: M1 - Dashboard and application navigation UI

  @TC-016 @m1ui
  Scenario: TC-016 Dashboard displays all summary groups
    When I execute UI test case "TC-016"

  @TC-017 @m1ui
  Scenario: TC-017 Dashboard category counts match categories
    When I execute UI test case "TC-017"

  @TC-018 @m1ui
  Scenario: TC-018 Dashboard low-stock count matches quantities below 5
    When I execute UI test case "TC-018"

  @TC-019 @m1ui
  Scenario: TC-019 Dashboard sales and revenue match sales
    When I execute UI test case "TC-019"

  @TC-020 @m1ui
  Scenario: TC-020 Dashboard client counts exclude the Admin
    When I execute UI test case "TC-020"

  @TC-021 @m1ui
  Scenario: TC-021 Dashboard counts update after a sale
    When I execute UI test case "TC-021"

  @TC-022 @m1ui
  Scenario: TC-022 Navigation highlights the active page
    When I execute UI test case "TC-022"

  @TC-023 @m1ui
  Scenario: TC-023 Guest opening an Admin category page is redirected to login
    When I execute UI test case "TC-023"

  @TC-024 @m1ui
  Scenario: TC-024 Guest opening protected Admin pages is redirected to login
    When I execute UI test case "TC-024"

  @TC-025 @m1ui
  Scenario: TC-025 Guest opening My Purchases is redirected to Client login
    When I execute UI test case "TC-025"

  @TC-026 @m1ui
  Scenario: TC-026 Client session cannot open Admin pages
    When I execute UI test case "TC-026"

  @TC-027 @m1ui
  Scenario: TC-027 Client root redirects to Plant Catalog
    When I execute UI test case "TC-027"

  @TC-028 @m1ui
  Scenario: TC-028 Guest header appears on Client pages
    When I execute UI test case "TC-028"

  @TC-029 @m1ui
  Scenario: TC-029 Logged-in Client header shows account links
    When I execute UI test case "TC-029"

  @TC-030 @m1ui
  Scenario: TC-030 Web sale timestamps display in Sri Lanka time
    When I execute UI test case "TC-030"

  @TC-185 @m1ui
  Scenario: TC-185 Dashboard summary links open their corresponding lists
    When I execute UI test case "TC-185"
