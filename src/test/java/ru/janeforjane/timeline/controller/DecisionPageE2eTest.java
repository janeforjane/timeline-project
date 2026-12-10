package ru.janeforjane.timeline.controller;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import ru.janeforjane.timeline.controller.dto.Branch;
import ru.janeforjane.timeline.llm.LlmClient;
import ru.janeforjane.timeline.security.JwtService;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class DecisionPageE2eTest {

    @LocalServerPort private int port;

    @MockBean private LlmClient llmClient;

    @Autowired private JwtService jwtService;

    private static Playwright playwright;
    private static Browser browser;

    @BeforeAll
    static void setUpBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch();
    }

    @AfterAll
    static void tearDownBrowser() {
        browser.close();
        playwright.close();
    }

    @BeforeEach
    void stubLlm() {
        when(llmClient.generate(anyString(), anyInt()))
                .thenReturn(
                        List.of(
                                new Branch("Ветка A", null, null),
                                new Branch("Ветка B", null, null)));
    }

    @Test
    void should_show_auth_screen_when_no_token() throws Exception {
        try (BrowserContext context = browser.newContext()) {
            Page page = context.newPage();
            page.navigate("http://localhost:" + port + "/");

            page.waitForFunction(
                    "() => !document.querySelector('#screen-auth').classList.contains('hidden')");
        }
    }

    @Test
    void should_render_tree_when_decision_submitted() throws Exception {
        String token = jwtService.generateToken(1L);
        try (BrowserContext context = browser.newContext()) {
            context.addInitScript("localStorage.setItem('timeline_token', '" + token + "')");
            Page page = context.newPage();
            page.navigate("http://localhost:" + port + "/");

            page.keyboard().press("Enter");
            page.fill("#decision", "Переехать в другой город");
            page.click("#create-btn");

            page.waitForSelector("#tree .node");
            page.waitForFunction("() => document.querySelectorAll('#tree .node').length >= 3");

            String treeText = page.textContent("#tree");

            assertTrue(
                    treeText.contains("Переехать в другой город"),
                    "Ожидали корневое решение в дереве");
        }
    }

    @Test
    void should_add_branches_when_node_clicked() throws Exception {
        String token = jwtService.generateToken(1L);
        try (BrowserContext context = browser.newContext()) {
            context.addInitScript("localStorage.setItem('timeline_token', '" + token + "')");
            Page page = context.newPage();
            page.navigate("http://localhost:" + port + "/");

            page.keyboard().press("Enter");
            page.fill("#decision", "Переехать в другой город");
            page.click("#create-btn");

            page.waitForSelector("#tree .node.clickable");
            page.click("#tree .node.clickable");

            page.waitForFunction("() => document.querySelectorAll('#tree .node').length >= 5");
        }
    }
}
