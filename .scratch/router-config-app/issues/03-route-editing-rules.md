# Route editing rules

Type: grilling
Status: resolved
Blocked by: 01, 02, 11

## Question

Which edits does the myai app accept and reject? Proposed while charting but not confirmed: exactly one route is the default route and it cannot be deleted; the router model and the classifier instruction are editable. Still to decide: renaming a route, the minimum number of routes, duplicate names, name and criteria limits (from ticket 02), and whether an invalid configuration can be saved at all.

Carried in from [Probe System One limits on the live server](11-probe-system-one-limits.md), proposed but not confirmed: the System One limits stay unverified, so use conservative rules. Route names limited to lowercase letters, digits, `_` and `-`; 2 to 24 routes; a modest character limit per criterion; and the router falls back to the default route when classification fails (today it answers HTTP 500), which is a change to the router beyond what [Router fetch and fallback behaviour](08-router-fetch-and-fallback.md) decided.

## Answer

Rules the myai app enforces on every save:

- **Default route.** Exactly one route is the default route. Deleting it is refused until another route has been made the default.
- **Route names.** 1 to 32 characters, starting with a lowercase letter, containing only lowercase letters, digits, `_` and `-`. Duplicates are refused.
- **Renaming.** Allowed freely. When the default route is renamed, the default follows the rename.
- **Number of routes.** At least 1, at most 24.
- **Text limits.** Each route's criteria is required and at most 300 characters. The classifier instruction is required and at most 300 characters. The 300 is an estimate of what fits the router model's context, not a measured limit.
- **Models.** The router model and every route's model are required. Several routes may share one model.
- **Saving.** A save is all-or-nothing and checked on the server. When any rule is broken it is refused and every problem is listed. A model that is not installed remains a warning only (see [Model choices in the UI](04-model-choices-in-the-ui.md)).
- **Editable.** The router model and the classifier instruction are editable like the routes.

Changes to the router that follow from these rules:

- **Fallback on failed classification.** When System One returns an error, times out or names an unknown route, the router uses the default route and logs the failure. It no longer answers HTTP 500 for that.
- **One route.** With a single route the router skips classification and sends every request to that route. The router model stays configured but is not called.

`GLOSSARY.md`: the definition of **Default route** now also covers failed classification.
