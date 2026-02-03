package com.example.demo;

import com.example.demo.db.BookRepository;
import com.example.demo.db.Book;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class BookGoogleIntegrationTests {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @Autowired
    private BookRepository bookRepository;

    static MockWebServer mockWebServer;

    @BeforeAll
    static void startServer() throws IOException {
        mockWebServer = new MockWebServer();
        mockWebServer.start();
    }

    @AfterAll
    static void stopServer() throws IOException {
        mockWebServer.shutdown();
    }

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        bookRepository.deleteAll();
    }

    @DynamicPropertySource
    static void overrideGoogleBaseUrl(DynamicPropertyRegistry registry) {
        registry.add(
                "google.books.base-url",
                () -> mockWebServer.url("/").toString()
        );
    }

    @Test
    void addBook_validGoogleId_returns201AndPersists() throws Exception {
        String googleResponse = """
            {
              "id": "test-google-id",
              "volumeInfo": {
                "title": "Clean Code",
                "authors": ["Robert C. Martin"],
                "pageCount": 464
              }
            }
            """;

        mockWebServer.enqueue(
                new MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody(googleResponse)
        );

        mockMvc.perform(post("/books/test-google-id"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Clean Code"))
                .andExpect(jsonPath("$.author").value("Robert C. Martin"))
                .andExpect(jsonPath("$.pageCount").value(464));

        assertThat(bookRepository.count()).isEqualTo(1);
        Book saved = bookRepository.findAll().get(0);
        assertThat(saved.getTitle()).isEqualTo("Clean Code");
    }

    @Test
    void addBook_invalidGoogleId_returns400AndDoesNotPersist() throws Exception {
        mockWebServer.enqueue(
                new MockResponse().setResponseCode(404)
        );

        mockMvc.perform(post("/books/invalid-id"))
                .andExpect(status().isBadRequest());

        assertThat(bookRepository.count()).isEqualTo(0);
    }

    @Test
    void addBook_missingVolumeInfo_returns400AndDoesNotPersist() throws Exception {
        String invalidResponse = """
            {
              "id": "bad-data"
            }
            """;

        mockWebServer.enqueue(
                new MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody(invalidResponse)
        );

        mockMvc.perform(post("/books/bad-data"))
                .andExpect(status().isBadRequest());

        assertThat(bookRepository.count()).isEqualTo(0);
    }
}
