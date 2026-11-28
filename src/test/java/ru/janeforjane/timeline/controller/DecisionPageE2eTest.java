package ru.janeforjane.timeline.controller;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DecisionPageE2eTest {

    @LocalServerPort private int port;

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

    @Test
    void should_render_tree_when_decision_submitted() throws Exception {
        try (BrowserContext context = browser.newContext()) {
            Page page = context.newPage();
            page.navigate("http://localhost:" + port + "/");

            page.keyboard().press("Enter");
            page.fill("#decision", "Переехать в другой город");
            page.click("#create-btn");

            page.waitForSelector("#tree .node");

            String treeText = page.textContent("#tree");

            assertTrue(
                    treeText.contains("Переехать в другой город"),
                    "Ожидали корневое решение в дереве");
            assertTrue(treeText.contains("Шаблонная ветка A"), "Ожидали ветку A в дереве");
            assertTrue(treeText.contains("Шаблонная ветка B"), "Ожидали ветку B в дереве");
        }
    }

    @Test
    void should_add_branches_when_node_clicked() throws Exception {
        try (BrowserContext context = browser.newContext()) {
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
