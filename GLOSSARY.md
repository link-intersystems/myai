# myai

The local inference server and the software around it: a router that picks a model per request, and an app to watch and configure it.

## Language

### Applications

**Myai app**:
The web application for operating the myai server. It contains the dashboard and the router configuration management.
_Avoid_: Dashboard (as a name for the whole application)

**Dashboard**:
The part of the myai app that shows which models are loaded on each Ollama server and how much VRAM they use.

**Router**:
The service that receives an inference request, classifies it into a route, and forwards it to that route's model.
_Avoid_: Proxy, gateway

### Servers

**Main server**:
The Ollama server that serves the models routes point to.
_Avoid_: GPU server

**Router server**:
The Ollama server that runs the router model.
_Avoid_: CPU server

### Routing

**Route**:
A named category of request, made up of a name, route criteria, and the model that serves it.
_Avoid_: Model selection, mapping

**Route table**:
The complete set of routes the router can choose between.

**Route criteria**:
The text that describes which requests belong to a route; the router model reads it to classify a request.
_Avoid_: Prompt, description

**Router model**:
The small model that classifies a request into a route. It is not one of the models a route serves.
_Avoid_: System One model, Nimble, classifier

**Classifier instruction**:
The sentence that tells the router model what it is choosing between when it classifies a request.
_Avoid_: Prompt, system prompt

**Default route**:
The one route used when a request cannot be classified: it carries no text to classify, or classification fails.
_Avoid_: Fallback route

**Router configuration**:
The route table, the default route, the router model and its classifier instruction, taken together as one document.
_Avoid_: Model selection, router settings

**Revision**:
The number that identifies one saved state of the router configuration; it goes up by one with every save.
_Avoid_: Version

**Packaged default**:
The router configuration shipped inside the router's image, used until the router has fetched one from the myai app.
