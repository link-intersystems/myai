# 18: Router survives failed classification and a single route

**What to build:** A request is no longer lost because classification went wrong. When the router model answers with an error, does not answer in time, or names a route that does not exist, the router sends the request to the default route and logs what happened. When the route table holds exactly one route, the router does not ask the router model at all and uses that route.

**Blocked by:** 17 (Router runs from the packaged default)

**Status:** ready-for-agent

Spec: [spec.md](../spec.md)

- [ ] A System One error response leads to the request being proxied to the default route's model, not to HTTP 500
- [ ] A System One timeout does the same
- [ ] An answer naming a route that is not in the route table does the same
- [ ] Each of these is logged with its reason
- [ ] With a one-route router configuration no classification call is made and the request goes to that route's model
- [ ] A request without routing text still goes to the default route
- [ ] All of the above are covered by tests through the router's HTTP interface
