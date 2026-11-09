package com.bibliomind.review.client;

import com.bibliomind.review.exception.BusinessRuleException;
import com.bibliomind.review.exception.InvalidRequestException;
import com.bibliomind.review.exception.ResourceNotFoundException;
import com.bibliomind.review.exception.ServiceUnavailableException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class FeignErrorDecoderTest {

    private final FeignErrorDecoder decoder = new FeignErrorDecoder();

    @Test
    void mapsBadRequestToInvalidRequest() {
        assertInstanceOf(InvalidRequestException.class, decoder.decode("BookClient#getBookById(Long)", response(400)));
    }

    @Test
    void mapsOtherClientErrorsToInvalidRequest() {
        assertInstanceOf(InvalidRequestException.class, decoder.decode("BookClient#getBookById(Long)", response(403)));
    }

    @Test
    void mapsNotFoundToResourceNotFound() {
        assertInstanceOf(ResourceNotFoundException.class, decoder.decode("BookClient#getBookById(Long)", response(404)));
    }

    @Test
    void mapsConflictToBusinessRule() {
        assertInstanceOf(BusinessRuleException.class, decoder.decode("LoanClient#checkLoan(Long,Long)", response(409)));
    }

    @Test
    void mapsServerFailureToServiceUnavailable() {
        assertInstanceOf(ServiceUnavailableException.class, decoder.decode("LoanClient#checkLoan(Long,Long)", response(503)));
    }

    private Response response(int status) {
        Request request = Request.create(
                Request.HttpMethod.GET,
                "http://remote-service/resource",
                Collections.emptyMap(),
                null,
                null,
                null
        );
        return Response.builder()
                .status(status)
                .reason("test")
                .request(request)
                .headers(Collections.emptyMap())
                .build();
    }
}
