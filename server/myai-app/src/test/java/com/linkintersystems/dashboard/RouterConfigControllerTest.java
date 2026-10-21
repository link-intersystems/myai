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
        when(models.installed()).thenReturn(new RouterModels.Installed(null, null));
        // The view resolver only keeps "router" from dispatching back to /router; templates are not rendered.
        var dashboard = new DashboardProperties(5, 3, List.of(
                new DashboardProperties.Server("AI Main", URI.create("http://main:11434"), null, null, null),
                new DashboardProperties.Server("AI Router", URI.create("http://router:11435"), null, null, null)));
        mvc = MockMvcBuilders.standaloneSetup(new RouterConfigController(store, models, dashboard))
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
        when(models.installed()).thenReturn(new RouterModels.Installed(List.of("small:latest"), List.of("tev1:4b")));

        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON).content(CONFIG))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Not installed on the server: big"));
        mvc.perform(get("/api/router-config")).andExpect(status().isNotFound());

        // "small" is accepted as the installed "small:latest".
        when(models.installed()).thenReturn(new RouterModels.Installed(List.of("small:latest", "big"), List.of("tev1:4b")));
        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON).content(CONFIG))
                .andExpect(status().isOk());

        when(models.installed()).thenReturn(new RouterModels.Installed(List.of("small:latest", "big"), List.of("other")));
        mvc.perform(put("/api/router-config").contentType(MediaType.APPLICATION_JSON).content(CONFIG))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Not installed on the server: tev1:4b"));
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
                .andExpect(model().attribute("config", store.defaults()));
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
        store.saveState(new RouterState(RouterState.Mode.DISABLED, null));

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
        store.saveState(new RouterState(RouterState.Mode.BYPASSED, "Gone"));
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
}
