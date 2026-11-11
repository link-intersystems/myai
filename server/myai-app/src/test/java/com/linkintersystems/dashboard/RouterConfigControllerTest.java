package com.linkintersystems.dashboard;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RouterConfigControllerTest {
    private static final String CONFIG = """
            {
              "routerModel": "tev1:4b",
              "instructions": "Choose a route.",
              "defaultRoute": "coding",
              "routes": [
                {"name": "fast", "model": "small", "condition": "Simple task."},
                {"name": "coding", "model": "big", "condition": "Anything else."}
              ]
            }
            """;

    @TempDir
    Path dataDir;

    private final RouterModels models = mock(RouterModels.class);
    private RouterConfigStore store;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        store = new RouterConfigStore(dataDir, new ObjectMapper());
        // By default the servers do not answer, so any model name is accepted.
        when(models.installed()).thenReturn(new RouterModels.Installed(null, null, Map.of()));
        // The view resolver only keeps "router" from dispatching back to /router; templates are not rendered.
        var dashboard = new DashboardProperties(5, 3, List.of(
                new DashboardProperties.Server("AI Main", URI.create("http://main:11434"), null, null, null, null),
                new DashboardProperties.Server("AI Router", URI.create("http://router:11435"), null, null, null, null),
                new DashboardProperties.Server("Strata", URI.create("http://strata:8080"), "secret", null,
                        DashboardProperties.Api.OPENAI, null)));
        mvc = MockMvcBuilders.standaloneSetup(new RouterConfigController(store, models, dashboard,
                        new RouterProperties("AI Main", "AI Router")))
                .setViewResolvers(new InternalResourceViewResolver("/templates/", ".html"))
                .build();
    }

    @Test
    void reportsNotFoundUntilAConfigurationIsSaved() throws Exception {
        mvc.perform(get("/api/router-config")).andExpect(status().isNotFound());
    }

    @Test
    void savesToTheDataDirectoryAndServesItBack() throws Exception {
        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON).content(CONFIG))
                .andExpect(status().isOk());

        assertTrue(Files.exists(dataDir.resolve("router-config.json")));
        mvc.perform(get("/api/router-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routerModel").value("tev1:4b"))
                .andExpect(jsonPath("$.defaultRoute").value("coding"))
                .andExpect(jsonPath("$.routes[1].model").value("big"))
                .andExpect(jsonPath("$.routeNamesUnique").doesNotExist());

        // A new store on the same directory sees it, as after a container restart.
        var reloaded = new RouterConfigStore(dataDir, new ObjectMapper()).load().orElseThrow();
        assertEquals("small", reloaded.routes().getFirst().model());
    }

    @Test
    void deleteRemovesTheSavedConfiguration() throws Exception {
        store.save(store.defaults());

        mvc.perform(delete("/api/router-config")).andExpect(status().isNoContent());

        assertFalse(Files.exists(dataDir.resolve("router-config.json")));
        mvc.perform(get("/api/router-config")).andExpect(status().isNotFound());
    }

    @Test
    void rejectsDuplicateRouteNamesAndUnknownDefaultRoute() throws Exception {
        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON)
                        .content(CONFIG.replace("\"name\": \"fast\"", "\"name\": \"coding\"")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("route names must be unique")));

        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON)
                        .content(CONFIG.replace("\"defaultRoute\": \"coding\"", "\"defaultRoute\": \"nope\"")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("default route must be one of the routes")));

        mvc.perform(get("/api/router-config")).andExpect(status().isNotFound());
    }

    @Test
    void rejectsModelsThatAreNotInstalledOnTheServer() throws Exception {
        when(models.installed()).thenReturn(new RouterModels.Installed(List.of("small:latest"), List.of("tev1:4b"), Map.of()));

        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON).content(CONFIG))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Not installed on the server: big"));
        mvc.perform(get("/api/router-config")).andExpect(status().isNotFound());

        // "small" is accepted as the installed "small:latest".
        when(models.installed()).thenReturn(new RouterModels.Installed(List.of("small:latest", "big"), List.of("tev1:4b"), Map.of()));
        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON).content(CONFIG))
                .andExpect(status().isOk());

        when(models.installed()).thenReturn(new RouterModels.Installed(List.of("small:latest", "big"), List.of("other"), Map.of()));
        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON).content(CONFIG))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Not installed on the server: tev1:4b"));
    }

    @Test
    void servesEachRouteWithItsServersUrlAndTokenToTheRouterOnly() throws Exception {
        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON)
                        .content(CONFIG.replace("\"model\": \"big\"", "\"model\": \"big\", \"server\": \"Strata\"")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/router-config"))
                .andExpect(jsonPath("$.routes[0].server").doesNotExist())
                .andExpect(jsonPath("$.routes[0].url").doesNotExist())
                .andExpect(jsonPath("$.routes[1].server").value("Strata"))
                .andExpect(jsonPath("$.routes[1].url").value("http://strata:8080"))
                .andExpect(jsonPath("$.routes[1].token").value("secret"));
        // Through nginx (the page, anyone on the LAN) the token is left out.
        mvc.perform(get("/api/router-config").header("X-Real-IP", "192.168.1.10"))
                .andExpect(jsonPath("$.routes[1].url").value("http://strata:8080"))
                .andExpect(jsonPath("$.routes[1].token").doesNotExist());
        assertEquals("Strata", store.load().orElseThrow().routes().get(1).server());
    }

    @Test
    void checksEachRoutesModelAgainstItsOwnServer() throws Exception {
        var withStrata = CONFIG.replace("\"model\": \"big\"", "\"model\": \"big\", \"server\": \"Strata\"");
        when(models.installed()).thenReturn(new RouterModels.Installed(List.of("small", "big"), List.of("tev1:4b"),
                Map.of("Strata", List.of("qwen3.8-flash-next"))));

        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON).content(withStrata))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Not installed on the server: big"));

        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON)
                        .content(withStrata.replace("\"model\": \"big\"", "\"model\": \"qwen3.8-flash-next\"")))
                .andExpect(status().isOk());

        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON)
                        .content(withStrata.replace("Strata", "Nope")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Unknown server: Nope"));
    }

    @Test
    void bypassToAServerWithATokenPassesItToTheRouter() throws Exception {
        putState("{\"mode\": \"bypassed\", \"bypassServer\": \"Strata\"}").andExpect(status().isOk());

        mvc.perform(get("/api/router-config"))
                .andExpect(jsonPath("$.bypass.url").value("http://strata:8080"))
                .andExpect(jsonPath("$.bypass.token").value("secret"));
        mvc.perform(get("/api/router-config").header("X-Real-IP", "192.168.1.10"))
                .andExpect(jsonPath("$.bypass.token").doesNotExist());
    }

    @Test
    void bypassPassesTheTargetModelOrLeavesItToTheClient() throws Exception {
        putState("{\"mode\": \"bypassed\", \"bypassServer\": \"Strata\"}").andExpect(status().isOk());
        mvc.perform(get("/api/router-config")).andExpect(jsonPath("$.bypass.model").doesNotExist());

        putState("{\"mode\": \"bypassed\", \"bypassServer\": \"Strata\", \"bypassModel\": \"qwen3.8\"}")
                .andExpect(status().isOk());

        mvc.perform(get("/api/router-config")).andExpect(jsonPath("$.bypass.model").value("qwen3.8"));
        mvc.perform(get("/api/router-state")).andExpect(jsonPath("$.bypassModel").value("qwen3.8"));
        assertEquals("qwen3.8", new RouterConfigStore(dataDir, new ObjectMapper()).state().bypassModel());
    }

    @Test
    void rejectsABypassModelThatIsNotInstalledOnTheTargetServer() throws Exception {
        when(models.installed()).thenReturn(new RouterModels.Installed(List.of("big"), List.of("tev1:4b"),
                Map.of("Strata", List.of("qwen3.8"))));

        putState("{\"mode\": \"bypassed\", \"bypassServer\": \"Strata\", \"bypassModel\": \"big\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Not installed on Strata: big"));
        assertEquals(RouterState.ENABLED, store.state());
    }

    @Test
    void rejectsEmptyRouteEntries() throws Exception {
        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON)
                        .content(CONFIG.replace("\"routes\": [", "\"routes\": [null,")))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/router-config")).andExpect(status().isNotFound());
    }

    @Test
    void editorShowsTheDefaultsWhenTheSavedFileIsUnreadable() throws Exception {
        Files.writeString(dataDir.resolve("router-config.json"), "{broken");

        mvc.perform(get("/router"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("saved", false))
                .andExpect(model().attribute("loadError", containsString("router-config.json")))
                .andExpect(model().attribute("config", withServer(store.defaults(), "AI Main")));
    }

    @Test
    void leavesBypassEvenIfItsModelIsNoLongerInstalled() throws Exception {
        store.saveState(new RouterState(RouterState.Mode.BYPASSED, "Strata", "big"));
        when(models.installed()).thenReturn(new RouterModels.Installed(List.of("big"), List.of("tev1:4b"),
                Map.of("Strata", List.of("qwen3.8"))));

        putState("{\"mode\": \"enabled\", \"bypassServer\": \"Strata\", \"bypassModel\": \"big\"}")
                .andExpect(status().isOk());
        assertEquals(RouterState.Mode.ENABLED, store.state().mode());
    }

    @Test
    void disabledRouterIsServedOnlyTheDefaultRoute() throws Exception {
        mvc.perform(get("/api/router-state")).andExpect(jsonPath("$.mode").value("enabled"));
        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON).content(CONFIG))
                .andExpect(status().isOk());

        putState("{\"mode\": \"disabled\"}").andExpect(status().isOk());

        assertTrue(Files.exists(dataDir.resolve("router-state.json")));
        assertEquals(RouterState.Mode.DISABLED, new RouterConfigStore(dataDir, new ObjectMapper()).state().mode());
        mvc.perform(get("/api/router-state")).andExpect(jsonPath("$.mode").value("disabled"));
        mvc.perform(get("/api/router-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultRoute").value("coding"))
                .andExpect(jsonPath("$.routes.length()").value(1))
                .andExpect(jsonPath("$.routes[0].model").value("big"));
        // The routes stay saved and editable while disabled.
        assertEquals(2, store.load().orElseThrow().routes().size());

        putState("{\"mode\": \"enabled\"}").andExpect(status().isOk());
        mvc.perform(get("/api/router-config")).andExpect(jsonPath("$.routes.length()").value(2));
    }

    @Test
    void disabledRouterWithoutSavedConfigurationIsServedTheDefaultRouteOfTheDefaults() throws Exception {
        store.saveState(new RouterState(RouterState.Mode.DISABLED, null, null));

        mvc.perform(get("/api/router-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routes.length()").value(1))
                .andExpect(jsonPath("$.routes[0].name").value(store.defaults().defaultRoute()));
    }

    @Test
    void bypassedRouterIsServedOnlyTheTargetServer() throws Exception {
        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON).content(CONFIG))
                .andExpect(status().isOk());

        putState("{\"mode\": \"bypassed\", \"bypassServer\": \"AI Router\"}").andExpect(status().isOk());

        mvc.perform(get("/api/router-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bypass.server").value("AI Router"))
                .andExpect(jsonPath("$.bypass.url").value("http://router:11435"))
                .andExpect(jsonPath("$.routes").doesNotExist());
        mvc.perform(get("/api/router-state")).andExpect(jsonPath("$.bypassServer").value("AI Router"));
        assertEquals(2, store.load().orElseThrow().routes().size());
    }

    @Test
    void bypassToAServerNoLongerConfiguredRoutesAsEnabled() throws Exception {
        store.saveState(new RouterState(RouterState.Mode.BYPASSED, "Gone", null));
        store.save(new ObjectMapper().readValue(CONFIG, RouterConfig.class));

        mvc.perform(get("/api/router-config")).andExpect(jsonPath("$.routes.length()").value(2));
    }

    @Test
    void rejectsInvalidStates() throws Exception {
        putState("{}").andExpect(status().isBadRequest());
        putState("{\"mode\": \"bypassed\"}").andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("needs a target server")));
        putState("{\"mode\": \"bypassed\", \"bypassServer\": \"Nope\"}").andExpect(status().isBadRequest())
                .andExpect(content().string("Unknown server: Nope"));
        assertEquals(RouterState.ENABLED, store.state());
    }

    @Test
    void readsStateFilesFromBeforeTheBypassMode() throws Exception {
        Files.writeString(dataDir.resolve("router-state.json"), "{\"enabled\": false}");

        assertEquals(RouterState.Mode.DISABLED, store.state().mode());
    }

    /** The editor shows routes without a server with router.model-server. */
    private static RouterConfig withServer(RouterConfig config, String server) {
        return new RouterConfig(config.routerModel(), config.instructions(), config.defaultRoute(),
                config.routes().stream().map(r -> new RouterConfig.Route(r.name(), r.model(), r.condition(), server))
                        .toList());
    }

    private org.springframework.test.web.servlet.ResultActions putState(String json) throws Exception {
        return mvc.perform(put("/api/router-state").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void packagedDefaultsAreAValidConfiguration() throws Exception {
        var defaults = new ObjectMapper().writeValueAsString(store.defaults());

        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON).content(defaults))
                .andExpect(status().isOk());
        assertEquals(4, store.load().orElseThrow().routes().size());
    }

    private static final String MODEL_ROUTES = """
            {
              "defaultRoute": {"server": "Strata"},
              "routes": [
                {"name": "review", "server": "AI Main", "model": "qwen3.8:27b"},
                {"name": "quick", "model": "small"}
              ]
            }
            """;

    @Test
    void modelRoutedRouterIsServedTheModelRoutesWithServerUrlsAndTokens() throws Exception {
        mvc.perform(put("/api/router-model-routes").contentType(MediaType.APPLICATION_JSON).content(MODEL_ROUTES))
                .andExpect(status().isOk());
        assertTrue(Files.exists(dataDir.resolve("router-model-routes.json")));

        putState("{\"mode\": \"model\"}").andExpect(status().isOk());

        mvc.perform(get("/api/router-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routes").doesNotExist())
                .andExpect(jsonPath("$.modelRouting.defaultRoute.server").value("Strata"))
                .andExpect(jsonPath("$.modelRouting.defaultRoute.url").value("http://strata:8080"))
                .andExpect(jsonPath("$.modelRouting.defaultRoute.token").value("secret"))
                .andExpect(jsonPath("$.modelRouting.defaultRoute.model").doesNotExist())
                .andExpect(jsonPath("$.modelRouting.routes[0].name").value("review"))
                .andExpect(jsonPath("$.modelRouting.routes[0].url").value("http://main:11434"))
                .andExpect(jsonPath("$.modelRouting.routes[0].model").value("qwen3.8:27b"))
                .andExpect(jsonPath("$.modelRouting.routes[1].url").doesNotExist());
        // Through nginx: no tokens.
        mvc.perform(get("/api/router-config").header("X-Real-IP", "10.0.0.1"))
                .andExpect(jsonPath("$.modelRouting.defaultRoute.token").doesNotExist());
    }

    @Test
    void modelRoutedRouterWithoutSavedRoutesSendsEverythingUnchangedToItsOwnOllama() throws Exception {
        store.saveState(new RouterState(RouterState.Mode.MODEL, null, null));

        mvc.perform(get("/api/router-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modelRouting.defaultRoute.url").doesNotExist())
                .andExpect(jsonPath("$.modelRouting.defaultRoute.model").doesNotExist())
                .andExpect(jsonPath("$.modelRouting.routes.length()").value(0));
    }

    @Test
    void rejectsInvalidModelRoutes() throws Exception {
        when(models.installed()).thenReturn(new RouterModels.Installed(List.of("big"), List.of("tev1:4b"),
                Map.of("Strata", List.of("qwen3.8"))));

        putModelRoutes("{\"defaultRoute\": {}, \"routes\": [{\"name\": \"a\"}, {\"name\": \"a\"}]}")
                .andExpect(status().isBadRequest()).andExpect(content().string("model route names must be unique"));
        putModelRoutes("{\"defaultRoute\": {}, \"routes\": [{\"name\": \"a b\"}]}")
                .andExpect(status().isBadRequest());
        putModelRoutes("{\"defaultRoute\": {\"server\": \"Nope\"}, \"routes\": []}")
                .andExpect(status().isBadRequest()).andExpect(content().string("Unknown server: Nope"));
        putModelRoutes("{\"defaultRoute\": {\"server\": \"Strata\", \"model\": \"big\"}, \"routes\": []}")
                .andExpect(status().isBadRequest()).andExpect(content().string("Not installed on the server: big"));
        assertEquals(ModelRoutes.EMPTY, store.modelRoutes());

        putModelRoutes("{\"defaultRoute\": {\"server\": \"Strata\", \"model\": \"\"}, \"routes\": [{\"name\": \"claude-opus-5-5\", \"model\": \"big\"}]}")
                .andExpect(status().isOk());
        assertEquals(new ModelRoutes(new ModelRoutes.Target("Strata", null),
                List.of(new ModelRoutes.Route("claude-opus-5-5", null, "big"))), store.modelRoutes());
    }

    @Test
    void modelRoutesStayWhenTheModeChanges() throws Exception {
        putModelRoutes(MODEL_ROUTES).andExpect(status().isOk());
        putState("{\"mode\": \"model\"}").andExpect(status().isOk());
        putState("{\"mode\": \"enabled\"}").andExpect(status().isOk());

        mvc.perform(get("/api/router-config")).andExpect(status().isNotFound());
        mvc.perform(get("/api/router-model-routes")).andExpect(jsonPath("$.routes.length()").value(2));
    }

    private org.springframework.test.web.servlet.ResultActions putModelRoutes(String json) throws Exception {
        return mvc.perform(put("/api/router-model-routes").contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
