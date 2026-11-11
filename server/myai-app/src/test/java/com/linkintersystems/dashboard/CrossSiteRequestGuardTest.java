package com.linkintersystems.dashboard;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CrossSiteRequestGuardTest {
    private final OllamaService service = mock(OllamaService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new DashboardController(service, mock(ContainerService.class),
                        mock(DashboardProperties.class), mock(GpuService.class)))
                .addInterceptors(new CrossSiteRequestGuard())
                .build();
    }

    @Test
    void rejectsAPullThatAForeignFormCouldSend() throws Exception {
        mvc.perform(post("/dashboard/servers/AI Main/pull").param("model", "big")
                        .contentType("application/x-www-form-urlencoded"))
                .andExpect(status().isForbidden());
        verify(service, never()).pull("AI Main", "big");
    }

    @Test
    void acceptsRequestsFromTheAppsOwnScripts() throws Exception {
        mvc.perform(post("/dashboard/servers/AI Main/pull").param("model", "big")
                        .header(CrossSiteRequestGuard.HEADER, "fetch"))
                .andExpect(status().isAccepted());
        verify(service).pull("AI Main", "big");

        mvc.perform(delete("/dashboard/servers/AI Main/models").param("model", "big"))
                .andExpect(status().isForbidden());
    }
}
