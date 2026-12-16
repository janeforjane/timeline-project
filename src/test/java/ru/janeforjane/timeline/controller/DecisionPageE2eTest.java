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
import java.util.UUID;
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

    @Test
    void should_complete_happy_path_when_registered_user() throws Exception {
        String login = "e2e_" + UUID.randomUUID().toString().substring(0, 8);
        try (BrowserContext context = browser.newContext()) {
            Page page = context.newPage();
            page.navigate("http://localhost:" + port + "/");

            page.waitForFunction(
                    "() => !document.querySelector('#screen-auth').classList.contains('hidden')");
            page.click("#tab-register");
            page.fill("#auth-login", login);
            page.fill("#auth-password", "password");
            page.click("#auth-submit");

            page.waitForFunction(
                    "() => !document.querySelector('#screen-ready').classList.contains('hidden')");
            page.keyboard().press("Enter");
            page.fill("#decision", "Переехать в другой город");
            page.click("#create-btn");

            page.waitForSelector("#tree .node");
            page.waitForFunction("() => document.querySelectorAll('#tree .node').length >= 3");

            page.waitForSelector("#tree .node.clickable");
            page.click("#tree .node.clickable");
            page.waitForFunction("() => document.querySelectorAll('#tree .node').length >= 5");

            page.click("#save-btn");
            page.waitForFunction(
                    "() => { const el = document.querySelector('#save-status');"
                            + " return el && !el.classList.contains('hidden')"
                            + " && el.textContent.includes('сохранено'); }");

            page.click("#history-btn");
            page.waitForSelector("#history-body tr[role='button']");
            assertTrue(
                    page.textContent("#history-body").contains("Переехать в другой город"),
                    "Ожидали сохранённое решение в истории");

            page.click("#history-body tr[role='button']");
            page.waitForSelector("#tree .node");
            assertTrue(
                    page.textContent("#tree").contains("Переехать в другой город"),
                    "Ожидали переоткрытое дерево с корневым решением");
        }
    }

    @Test
    void should_show_error_when_wrong_password() throws Exception {
        try (BrowserContext context = browser.newContext()) {
            Page page = context.newPage();
            page.navigate("http://localhost:" + port + "/");

            page.waitForFunction(
                    "() => !document.querySelector('#screen-auth').classList.contains('hidden')");
            page.fill("#auth-login", "alice");
            page.fill("#auth-password", "wrong-password");
            page.click("#auth-submit");

            page.waitForFunction(
                    "() => !document.querySelector('#auth-error').classList.contains('hidden')");
            assertTrue(
                    page.textContent("#auth-error").contains("неверный логин или пароль"),
                    "Ожидали сообщение об ошибке входа");
        }
    }

    @Test
    void should_show_message_when_decision_input_empty() throws Exception {
        String token = jwtService.generateToken(1L);
        try (BrowserContext context = browser.newContext()) {
            context.addInitScript("localStorage.setItem('timeline_token', '" + token + "')");
            Page page = context.newPage();
            page.navigate("http://localhost:" + port + "/");

            page.keyboard().press("Enter");
            page.fill("#decision", "");
            page.click("#create-btn");

            page.waitForFunction(
                    "() => !document.querySelector('#input-error').classList.contains('hidden')");
            assertTrue(
                    page.textContent("#input-error").contains("не может быть пустым"),
                    "Ожидали сообщение о пустом вводе");
        }
    }
}
