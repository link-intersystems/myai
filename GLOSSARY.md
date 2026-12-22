# myai

The local inference server and the software around it: a router that picks a model per request, and an app to watch and configure it.

## Language

### Applications

**Myai app**:
The one application that operates the myai server: it manages services, contains the router, and shows the dashboard.
_Avoid_: Dashboard (as a name for the whole application)

**Dashboard**:
The part of the myai app that gives an overview of all services, their state, loaded models and metrics.

**Router**:
The part of the myai app that receives an inference request on its OpenAI- or Anthropic-compatible endpoint and forwards it to a service according to the active routing strategy.
_Avoid_: Proxy, gateway

### Services

**Service**:
One configured instance of a service type that serves models over an OpenAI- or Anthropic-compatible API.
_Avoid_: LLM service, node, server, main server, router server

**Managed service**:
A service that the myai app runs on the myai server and can start, restart and stop; only it has a device assignment.

**Restart required**:
The state of a running managed service whose saved settings differ from the settings it was started with; they take effect when the user restarts it.
_Avoid_: Dirty, pending

**Image version**:
A tag of the container image a managed service runs, as published in its registry; choosing another one takes effect on restart.
_Avoid_: Version, release

**Image variant**:
The build flavour an image version belongs to, such as ROCm or Vulkan, read from its tag; only image versions of the same variant are compared.

**Floating image version**:
An image version whose tag moves to newer builds, such as `latest` or `main`; it has no order, only a changing content.

**Updateable**:
The state of a managed service for which a newer image version of the same variant exists than the one it is set to.
_Avoid_: Outdated, update available

**Update check**:
A look at the registry of a managed service's image for its image versions; the result of the last one decides whether the service is updateable.
_Avoid_: Version check, poll

**Secret**:
A value the myai app needs but never shows again once saved, such as a password or token. Admins manage the myai server's own secrets on the Secrets page; a service's secrets live with that service.

**Registry credential**:
The user name and password or access token an admin registers for an image registry, with which the myai app reads its image versions and pulls its images.
_Avoid_: Registry login, registry account

**Host name**:
The name under which the other containers on the myai server reach a managed service, made from its name; renaming the service changes it after a restart.

**URL name**:
The fixed name under which clients reach a service's web interfaces (`/services/<URL name>/…`) and routing strategies refer to it, chosen by the admin; without one it is the service's id. Several services may share a URL name, so a recreated service takes over the old one's address, but only one of them runs at a time.
_Avoid_: Alias, slug

**Backup**:
A file with the configured services and routing strategies of a myai server, optionally with the services' secrets, that an admin exports on the Tools page and imports into the same or another myai server.

**Container files**:
The files inside the container of a managed service, running or stopped, that an admin can browse, view and download, but not change.
_Avoid_: Service files

**Read budget**:
The most time and data the myai app spends reading a directory or the end of a file in a container whose files it cannot read directly, such as a stopped one, before it shows what it has; an admin sets it.

**Incomplete listing**:
The entries of a directory in container files as far as the read budget allowed; entries may be missing anywhere in it.

**External service**:
A service that runs elsewhere and that the myai app only sends requests to; it has an address and credentials, but no lifecycle and no device assignment; instead it is active or deactivated (**Active service**).
_Avoid_: Remote server

**Active service**:
A service the router may send requests to: a managed service while it runs, an external service while the user has not deactivated it. The router rejects a request routed to an inactive service.
_Avoid_: Enabled service, online service

**Service type**:
The kind of a service, such as Ollama or Strata, contributed by a plugin; it decides which settings and which model selection a service of that kind has.
_Avoid_: LLM service type, node type, provider

**Unknown-type service**:
A service whose service type is no longer provided by any plugin; it stays configured and visible but cannot be started or edited, only stopped and removed.
_Avoid_: Broken service, orphan

**Device**:
A GPU, identified by the slot it sits in, or the CPU of the myai server, that a service can run models on. Integrated GPUs count as devices too.
_Avoid_: LLM device, hardware, card

**GPU number**:
The number by which the user knows a GPU of the myai server, shown as "GPU 0", "GPU 1", …: every GPU found on the server, integrated ones included, counted from 0 in the order of its PCI address. The CPU has none, and a GPU that is no longer found loses its number, so the GPUs after it move up.
_Avoid_: GPU index, card number

**Device assignment**:
The devices a service may run models on. One device, the CPU included, can be assigned to several services.

**Missing device**:
A device that is still part of a device assignment but is no longer found on the myai server; a service with a missing device cannot start.

**Telemetry histogram**:
The bar chart of one measurement of a device (load, temperature, power or memory) over the last 5 minutes.
_Avoid_: Device history, histogram telemetry

**Device conflict**:
The situation where a service is to be started while a running service shares one of its assigned devices; the user is warned and decides whether to stop the running one, start anyway, or cancel.

**Available model**:
A model that a service can serve: for an open model selection, every model installed on it; for a fixed model selection, the one model chosen from its model catalog.

**Installed model**:
A model whose files are in a service's model storage, whether or not the service is running. For a fixed model selection, several models can be installed while only the chosen one is available.
_Avoid_: Downloaded model, pulled model

**Model manager**:
The part of a service's page that lists its installed models, installs and removes them, and shows the free disk space of their storage; it works whether or not the service is running.

**Model catalog**:
The predefined set of models a service type with a fixed model selection can run.

**Open model selection**:
A model selection in which the user installs and removes models on the service, as with Ollama.

**Fixed model selection**:
A model selection in which the user chooses one model from the model catalog of the service type, as with Strata; changing it takes effect on restart.

### Routing

**Routing strategy**:
A named, configured way the router chooses the service and model for a request, of one routing strategy type; there can be several, also of the same type, and at most one is active at a time. While none is active, the router rejects every request.
_Avoid_: Router mode, router instance

**Routing strategy type**:
The kind of a routing strategy, such as payload-based routing, model-based routing or passthrough, contributed by a plugin.

**Payload-based routing**:
A routing strategy in which the router model reads the request's content and picks the route whose route criteria it matches.
_Avoid_: Content-based routing

**Model-based routing**:
A routing strategy in which the model named in the request picks the route.

**Passthrough**:
A routing strategy that forwards every request unchanged to one service, optionally replacing the requested model.
_Avoid_: Bypass, disabled routing

**Route**:
A named destination of a routing strategy: a model on a service, together with what selects it, such as route criteria or a request model.
_Avoid_: Model selection, mapping

**Route table**:
The complete set of routes a routing strategy can choose between.

**Route criteria**:
The text that describes which requests belong to a route in payload-based routing; the router model reads it to classify a request.
_Avoid_: Prompt, description

**Router model**:
The small model, an available model of a service the payload-based routing names, that classifies a request into a route in payload-based routing. It is not one of the models a route serves.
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

**Effort override**:
The effort (low, medium, high or max) the router writes into every messages and chat completions request it forwards, replacing the client's: set for a whole routing strategy, or, when the strategy sets none, per route; without either the client's effort stays.
_Avoid_: Reasoning level, thinking budget

**Revision**:
The number that identifies one saved state of the router configuration; it goes up by one with every save.
_Avoid_: Version

### Profiles

**Profile**:
A named selection of services and at most one routing strategy that the user switches to as a whole; it may be empty.
_Avoid_: LLM profile, profile set, preset, router instance

**Active profile**:
The profile the user last switched to. While it is active, exactly its services are active and its routing strategy, or none, is the active routing strategy. Any change the user makes by hand to which services or routing strategy are active ends it, leaving no active profile.
_Avoid_: Current profile, selected profile

**No active profile**:
The state in which no profile is active and the user starts and stops services and activates routing strategies by hand. Switching to it changes nothing that is running.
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
