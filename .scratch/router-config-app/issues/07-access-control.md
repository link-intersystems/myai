# Access control for router configuration

Type: grilling
Status: resolved

## Question

Is the current posture (no auth, no CSRF protection, trusted LAN behind nginx) acceptable for a page that can redirect all inference to any model and rewrite the route criteria? Proposed while charting but not confirmed: yes, auth stays out of scope. If yes, this ticket is ruled out of scope on the map.

## Answer

- **No login.** The router configuration page has no authentication, like everything else behind nginx. Adding auth is out of scope for this effort.
- **Cross-site check.** The app rejects state-changing requests under `/router/` that come from another site, judged by the browser's `Origin` or `Sec-Fetch-Site` header. No tokens and no Spring Security. `GET` requests, including `current.json`, are not affected.
- **Existing dashboard endpoints.** The dashboard's pull and delete endpoints stay as they are; giving them the same check is out of scope for this effort.
- **Readable JSON.** `current.json` may be read by anyone on the LAN; it holds no secrets.
- **Not decided here.** What the check does with a state-changing request that carries neither header (a non-browser client such as `curl`). Letting it through is consistent with the no-login posture, but this was not put to the user.
