package com.example.demo.google;

import com.example.demo.db.Book;
import com.example.demo.db.BookRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GoogleBookService {
    private final RestClient restClient;
    private final BookRepository bookRepository;

    public GoogleBookService(
            BookRepository bookRepository,
            @Value("${google.books.base-url:https://www.googleapis.com/books/v1}") String baseUrl) {
        this.bookRepository = bookRepository;
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public GoogleBook searchBooks(String query, Integer maxResults, Integer startIndex) {
        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/volumes")
                        .queryParam("q", query)
                        .queryParam("maxResults", maxResults != null ? maxResults : 10)
                        .queryParam("startIndex", startIndex != null ? startIndex : 0)
                        .build())
                .retrieve()
                .body(GoogleBook.class);
    }

    public Book fetchAndSaveBook(String googleId) {

        GoogleBook.Item item;
        try {
            item = restClient.get()
                    .uri("/volumes/{id}", googleId)
                    .retrieve()
                    .body(GoogleBook.Item.class);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid Google Books volume ID"
            );
        }

        if (item == null || item.volumeInfo() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Missing Google Books data"
            );
        }

        return bookRepository.save(mapToBook(item));
    }

    private Book mapToBook(GoogleBook.Item item) {
        GoogleBook.VolumeInfo info = item.volumeInfo();

        Book book = new Book();
        book.setId(item.id());
        book.setTitle(info.title());
        book.setAuthor(
                info.authors() != null && !info.authors().isEmpty()
                        ? info.authors().get(0)
                        : "Unknown"
        );
        book.setPageCount(info.pageCount());

        return book;
    }

}

