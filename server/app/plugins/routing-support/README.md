# myai-plugins-routing-support

Library (not a plugin) bundled into the routing strategy plugins: route tables stored as JSON in one setting (`RouteTable`), a route's optional effort (`RouteEffort`, field `effort`, empty or an `Effort` name), route rows from forms (`FormRows`, fields `route-<n>-<field>`, `route-<n>-delete`) and for pages (`RouteRows`, routes to deleted services marked). Its test-jar has `FakeServices`, a page and routing context for plugin tests.
