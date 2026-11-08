package com.bibliomind.loan.client;

import com.bibliomind.loan.dto.BookInfo;
import com.bibliomind.loan.exception.BadGatewayException;
import com.bibliomind.loan.exception.BadRequestException;
import com.bibliomind.loan.exception.BusinessRuleException;
import com.bibliomind.loan.exception.ResourceNotFoundException;
import com.bibliomind.loan.exception.ServiceUnavailableException;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;

class BookServiceAdapterTest {

    private BookClient bookClient;
    private BookServiceAdapter adapter;

    @BeforeEach
    void setUp() {
        bookClient = mock(BookClient.class);
        adapter = new BookServiceAdapter(bookClient);
    }

    @Test
    void updatesStockWithOneReadAndOneWrite() {
        when(bookClient.getBook(7L)).thenReturn(book(7L, 3));
        when(bookClient.updateStock(7L, 2)).thenReturn(book(7L, 2));

        adapter.updateStock(7L, -1);

        verify(bookClient).getBook(7L);
        verify(bookClient).updateStock(7L, 2);
    }

    @Test
    void doesNotWriteWhenStockIsEmpty() {
        when(bookClient.getBook(7L)).thenReturn(book(7L, 0));

        assertThrows(BusinessRuleException.class, () -> adapter.updateStock(7L, -1));

        verify(bookClient).getBook(7L);
        verify(bookClient, never()).updateStock(7L, -1);
    }

    @Test
    void rejectsBookResponseWithoutStock() {
        when(bookClient.getBook(7L)).thenReturn(book(7L, null, false));

        assertThrows(BadGatewayException.class, () -> adapter.updateStock(7L, -1));

        verify(bookClient).getBook(7L);
        verify(bookClient, never()).updateStock(7L, 0);
    }

    @Test
    void rejectsArchivedBookBeforeUpdatingStock() {
        when(bookClient.getBook(7L)).thenReturn(book(7L, 3, true));

        assertThrows(BusinessRuleException.class, () -> adapter.updateStock(7L, -1));

        verify(bookClient).getBook(7L);
        verify(bookClient, never()).updateStock(anyLong(), anyInt());
    }

    @Test
    void rejectsBookResponseWithoutArchiveState() {
        when(bookClient.getBook(7L)).thenReturn(book(7L, 3, null));

        assertThrows(BadGatewayException.class, () -> adapter.updateStock(7L, -1));

        verify(bookClient).getBook(7L);
        verify(bookClient, never()).updateStock(anyLong(), anyInt());
    }

    @Test
    void mapsMissingBookToNotFound() {
        when(bookClient.getBook(7L)).thenThrow(feignError(404));

        assertThrows(ResourceNotFoundException.class, () -> adapter.getBook(7L));
    }

    @Test
    void mapsUnexpectedClientErrorToBadGateway() {
        when(bookClient.getBook(7L)).thenThrow(feignError(401));

        assertThrows(BadGatewayException.class, () -> adapter.getBook(7L));
    }

    @Test
    void mapsClientValidationErrorToBadRequest() {
        when(bookClient.getBook(7L)).thenThrow(feignError(400));

        assertThrows(BadRequestException.class, () -> adapter.getBook(7L));
    }

    @Test
    void mapsDownstreamServerErrorToServiceUnavailable() {
        when(bookClient.getBook(7L)).thenThrow(feignError(503));

        assertThrows(ServiceUnavailableException.class, () -> adapter.getBook(7L));
    }

    private BookInfo book(Long id, Integer stock) {
        return book(id, stock, false);
    }

    private BookInfo book(Long id, Integer stock, Boolean archived) {
        return new BookInfo(id, "Title", "Author", "ISBN", null, 10.0, stock,
                stock != null && stock > 0, archived);
    }

    private FeignException feignError(int status) {
        Request request = Request.create(
                Request.HttpMethod.GET,
                "http://book-service/books/7",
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
        return FeignException.errorStatus("BookClient#getBook", response);
    }
}