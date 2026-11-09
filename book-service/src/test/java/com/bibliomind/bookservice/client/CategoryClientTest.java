package com.bibliomind.bookservice.client;

import com.bibliomind.bookservice.exception.CategoryNotFoundException;
import com.bibliomind.bookservice.exception.CategoryServiceUnavailableException;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertThrows;

class CategoryClientTest {

    private final CategoryClient client = id -> null;

    @Test
    void mapsMissingCategoryToNotFound() {
        assertThrows(CategoryNotFoundException.class,
                () -> client.categoryFallback(2L, feignError(404)));
    }

    @Test
    void mapsDownstreamFailureToUnavailable() {
        assertThrows(CategoryServiceUnavailableException.class,
                () -> client.categoryFallback(2L, feignError(503)));
    }

    private FeignException feignError(int status) {
        Request request = Request.create(
                Request.HttpMethod.GET,
                "http://category-service/categories/2",
                Collections.emptyMap(),
                null,
                StandardCharsets.UTF_8,
                null
        );
        Response response = Response.builder()
                .status(status)
                .reason("Downstream error")
                .request(request)
                .headers(Collections.emptyMap())
                .build();
        return FeignException.errorStatus("CategoryClient#getCategoryById", response);
    }
}
