package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest(properties = {"myai.plugins.directory=build/test-plugins", "myai.data-dir=build/test-data"})
@AutoConfigureMockMvc
class MyaiApplicationSemiIntegrationTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void sendsVisitorsWithoutLoginToTheLoginPage() {
        assertThat(mvc.get().uri("/")).hasRedirectedUrl("/login");
        assertThat(mvc.get().uri("/login"))
                .hasStatusOk()
                .bodyText()
                .contains("<title>Log in</title>").doesNotContain("LLM services");
    }
}
