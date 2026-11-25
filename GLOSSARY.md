# myai

The local inference server and the software around it: a router that picks a model per request, and an app to watch and configure it.

## Language

### Applications

**Myai app**:
The one application that operates the myai server: it manages LLM services, contains the router, and shows the dashboard.
_Avoid_: Dashboard (as a name for the whole application)

**Dashboard**:
The part of the myai app that gives an overview of all LLM services, their state, loaded models and metrics.

**Router**:
The part of the myai app that receives an inference request on its OpenAI- or Anthropic-compatible endpoint and forwards it to an LLM service according to the active routing strategy.
_Avoid_: Proxy, gateway

### LLM services

**LLM service**:
One configured instance of an LLM service type that serves models over an OpenAI- or Anthropic-compatible API.
_Avoid_: Node, server, main server, router server

**Managed LLM service**:
An LLM service that the myai app runs on the myai server and can start, restart and stop; only it has a device assignment.

**Restart required**:
The state of a running managed LLM service whose saved settings differ from the settings it was started with; they take effect when the user restarts it.
_Avoid_: Dirty, pending

**Image version**:
A tag of the container image a managed LLM service runs, as published in its registry; choosing another one takes effect on restart.
_Avoid_: Version, release

**Image variant**:
The build flavour an image version belongs to, such as ROCm or Vulkan, read from its tag; only image versions of the same variant are compared.

**Floating image version**:
An image version whose tag moves to newer builds, such as `latest` or `main`; it has no order, only a changing content.

**Updateable**:
The state of a managed LLM service for which a newer image version of the same variant exists than the one it is set to.
_Avoid_: Outdated, update available

**Update check**:
A look at the registry of a managed LLM service's image for its image versions; the result of the last one decides whether the service is updateable.
_Avoid_: Version check, poll

**Secret**:
A value the myai app needs but never shows again once saved, such as a password or token. Admins manage the myai server's own secrets on the Secrets page; an LLM service's secrets live with that service.

**Registry credential**:
The user name and password or access token an admin registers for an image registry, with which the myai app reads its image versions and pulls its images.
_Avoid_: Registry login, registry account

**Host name**:
The name under which the other containers on the myai server reach a managed LLM service, made from its name; renaming the service changes it after a restart.

**URL name**:
The fixed name under which clients reach an LLM service's web interfaces (`/services/<URL name>/…`) and routing strategies refer to it, chosen by the admin; without one it is the service's id. Several LLM services may share a URL name, so a recreated service takes over the old one's address, but only one of them runs at a time.
_Avoid_: Alias, slug

**Backup**:
A file with the configured LLM services and routing strategies of a myai server, optionally with the services' secrets, that an admin exports on the Tools page and imports into the same or another myai server.

**Container files**:
The files inside the container of a managed LLM service, running or stopped, that an admin can browse, view and download, but not change.
_Avoid_: Service files

**Read budget**:
The most time and data the myai app spends reading a directory or the end of a file in a container whose files it cannot read directly, such as a stopped one, before it shows what it has; an admin sets it.

**Incomplete listing**:
The entries of a directory in container files as far as the read budget allowed; entries may be missing anywhere in it.

**External LLM service**:
An LLM service that runs elsewhere and that the myai app only sends requests to; it has an address and credentials, but no lifecycle and no device assignment; instead it is active or deactivated (**Active LLM service**).
_Avoid_: Remote server

**Active LLM service**:
An LLM service the router may send requests to: a managed LLM service while it runs, an external LLM service while the user has not deactivated it. The router rejects a request routed to an inactive LLM service.
_Avoid_: Enabled service, online service

**LLM service type**:
The kind of an LLM service, such as Ollama or Strata, contributed by a plugin; it decides which settings and which model selection an LLM service of that kind has.
_Avoid_: Node type, provider

**Unknown-type LLM service**:
An LLM service whose LLM service type is no longer provided by any plugin; it stays configured and visible but cannot be started or edited, only stopped and removed.
_Avoid_: Broken service, orphan

**LLM device**:
A GPU, identified by the slot it sits in, or the CPU of the myai server, that an LLM service can run models on. Integrated GPUs count as LLM devices too.
_Avoid_: Hardware, card

**GPU number**:
The number by which the user knows a GPU of the myai server, shown as "GPU 0", "GPU 1", …: every GPU found on the server, integrated ones included, counted from 0 in the order of its PCI address. The CPU has none, and a GPU that is no longer found loses its number, so the GPUs after it move up.
_Avoid_: GPU index, card number

**Device assignment**:
The LLM devices an LLM service may run models on. One LLM device, the CPU included, can be assigned to several LLM services.

**Missing device**:
An LLM device that is still part of a device assignment but is no longer found on the myai server; an LLM service with a missing device cannot start.

**Telemetry histogram**:
The bar chart of one measurement of an LLM device (load, temperature, power or memory) over the last 5 minutes.
_Avoid_: Device history, histogram telemetry

**Device conflict**:
The situation where an LLM service is to be started while a running LLM service shares one of its assigned LLM devices; the user is warned and decides whether to stop the running one, start anyway, or cancel.

**Available model**:
A model that an LLM service can serve: for an open model selection, every model installed on it; for a fixed model selection, the one model chosen from its model catalog.

**Model catalog**:
The predefined set of models an LLM service type with a fixed model selection can run.

**Open model selection**:
A model selection in which the user installs and removes models on the LLM service, as with Ollama.

**Fixed model selection**:
A model selection in which the user chooses one model from the model catalog of the LLM service type, as with Strata; changing it takes effect on restart.

### Routing

**Routing strategy**:
A named, configured way the router chooses the LLM service and model for a request, of one routing strategy type; there can be several, also of the same type, and at most one is active at a time. While none is active, the router rejects every request.
_Avoid_: Router mode, router instance

**Routing strategy type**:
The kind of a routing strategy, such as payload-based routing, model-based routing or passthrough, contributed by a plugin.

**Payload-based routing**:
A routing strategy in which the router model reads the request's content and picks the route whose route criteria it matches.
_Avoid_: Content-based routing

**Model-based routing**:
A routing strategy in which the model named in the request picks the route.

**Passthrough**:
A routing strategy that forwards every request unchanged to one LLM service, optionally replacing the requested model.
_Avoid_: Bypass, disabled routing

**Route**:
A named destination of a routing strategy: a model on an LLM service, together with what selects it, such as route criteria or a request model.
_Avoid_: Model selection, mapping

**Route table**:
The complete set of routes a routing strategy can choose between.

**Route criteria**:
The text that describes which requests belong to a route in payload-based routing; the router model reads it to classify a request.
_Avoid_: Prompt, description

**Router model**:
The small model, an available model of an LLM service the payload-based routing names, that classifies a request into a route in payload-based routing. It is not one of the models a route serves.
_Avoid_: Jeff model, System One model, Nimble, classifier

**Classifier instruction**:
The sentence that tells the router model what it is choosing between when it classifies a request.
_Avoid_: Prompt, system prompt

**Default route**:
The route used when no other route applies: the request cannot be classified, or its model matches no route.
_Avoid_: Fallback route

**Router configuration**:
The routing strategies with their settings and which one, if any, is active, taken together.
_Avoid_: Router settings

**Router API mode**:
The API, OpenAI or Anthropic, that a routing strategy chooses for the router to answer in while it is active, when the request itself does not say which API it uses, such as a request for the model list; OpenAI unless chosen otherwise, and also while no routing strategy is active.
_Avoid_: Model list format, API flavor setting

**Revision**:
The number that identifies one saved state of the router configuration; it goes up by one with every save.
_Avoid_: Version

### LLM profiles

**LLM profile**:
A named selection of LLM services and at most one routing strategy that the user switches to as a whole; it may be empty.
_Avoid_: Profile set, preset, router instance

**Active LLM profile**:
The LLM profile the user last switched to. While it is active, exactly its LLM services are active and its routing strategy, or none, is the active routing strategy. Any change the user makes by hand to which LLM services or routing strategy are active ends it, leaving no active LLM profile.
_Avoid_: Current profile, selected profile

**No active LLM profile**:
The state in which no LLM profile is active and the user starts and stops LLM services and activates routing strategies by hand. Switching to it changes nothing that is running.
_Avoid_: Manual profile, default profile

### Audit log

**Audit log**:
The record of every conversation that agents have through the router, with the exact requests and responses, kept on the myai server for admins and, for their own conversations, for each user.
_Avoid_: Request log, chat history

**Agent**:
A client program that talks to models through the router on a user's behalf, such as Claude Code, OpenCode, Codex or GitHub Copilot.
_Avoid_: Client, tool

**Agent support**:
What a plugin contributes to recognize one agent's requests and to tell which audit session and thread they belong to and what conversation they contain.
_Avoid_: Agent plugin (as a name for the contribution), agent adapter

**Audit session**:
The requests of one agent session as the audit log groups them: by the session ID the agent sends, or, if it sends none, by API token and time.
_Avoid_: Session (alone), conversation

**Thread**:
One continuous conversation within an audit session, of which only the latest request and its response are kept; subagents and compacted history form threads of their own.
_Avoid_: Conversation, chat
