package com.shreyas.aichatbot;

import com.shreyas.aichatbot.ai.AiEvent;
import com.shreyas.aichatbot.ai.AiRouter;
import com.shreyas.aichatbot.model.ChatHistory;
import com.shreyas.aichatbot.model.User;
import com.shreyas.aichatbot.repository.ChatHistoryRepository;
import com.shreyas.aichatbot.repository.ChatSessionRepository;
import com.shreyas.aichatbot.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import reactor.core.publisher.Flux;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:mentor;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.ai.google.genai.api-key=test-placeholder",
        "app.security.token-secret=test-only-signing-value",
        "spring.config.import=optional:file:absent-test-secrets.properties"
})
@AutoConfigureMockMvc
class AiChatbotApplicationTests {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired ChatSessionRepository sessions;
    @Autowired ChatHistoryRepository history;
    @MockitoBean AiRouter router;

    @Test
    void savesAndAcknowledgesFirstReplyAndReplaysRetry() throws Exception {
        User owner = createUser("owner");
        createUser("other");
        given(router.stream(eq("auto"), anyList()))
                .willReturn(Flux.just(new AiEvent.Model("gemini", "Gemini", null), new AiEvent.Text("Hello!")));
        String requestBody = """
                {"message":"Hello","sessionId":"session-first","requestId":"request-first"}
                """;

        performStream("owner", requestBody, "done");
        performStream("owner", requestBody, "Hello!");

        assertThat(sessions.findById("session-first").orElseThrow().getUserId()).isEqualTo(owner.getId());
        assertThat(history.findBySessionIdAndUsernameOrderByIdAsc("session-first", "owner"))
                .singleElement().extracting(ChatHistory::getState).isEqualTo(ChatHistory.State.COMPLETED);
        mvc.perform(get("/ai/history/session-first").with(user("other")))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(post("/ai/chat/stream").with(user("other")).with(csrf())
                        .contentType("application/json").content(requestBody))
                .andExpect(status().isNotFound());
    }

    @Test
    void failedPromptCanBeRetriedWithoutCreatingAnotherTurn() throws Exception {
        createUser("retry-user");
        String body = """
                {"message":"Please answer","sessionId":"session-retry","requestId":"request-retry"}
                """;
        given(router.stream(eq("auto"), anyList()))
                .willReturn(Flux.error(new IllegalStateException()), Flux.just(new AiEvent.Text("Recovered")));

        performStream("retry-user", body, "\"e\"");
        mvc.perform(get("/ai/history/session-retry").with(user("retry-user")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].state").value("FAILED"));
        performStream("retry-user", body, "done");
        assertThat(history.findBySessionIdAndUsernameOrderByIdAsc("session-retry", "retry-user"))
                .singleElement().extracting(ChatHistory::getAiResponse).isEqualTo("Recovered");
    }

    @Test
    void rejectsMissingCsrfAndDisablesLegacyRecoveryByDefault() throws Exception {
        mvc.perform(post("/ai/chat/stream").with(user("example")).contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/forgot/start").with(csrf()).contentType("application/json").content("{}"))
                .andExpect(status().isServiceUnavailable());
    }

    private User createUser(String name) {
        return users.save(new User(name, "unused-test-hash", name + "@example.test", name, LocalDateTime.now()));
    }

    private void performStream(String username, String body, String expected) throws Exception {
        var response = mvc.perform(post("/ai/chat/stream").with(user(username)).with(csrf())
                        .contentType("application/json").accept("text/event-stream").content(body))
                .andExpect(request().asyncStarted()).andReturn();
        response.getAsyncResult(10_000);
        mvc.perform(asyncDispatch(response)).andExpect(status().isOk())
                .andExpect(content().string(containsString(expected)));
    }
}
