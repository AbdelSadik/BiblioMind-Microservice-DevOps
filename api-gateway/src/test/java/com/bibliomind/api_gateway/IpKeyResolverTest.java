package com.bibliomind.api_gateway;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.test.StepVerifier;

import java.net.InetSocketAddress;

class IpKeyResolverTest {

	private final KeyResolver keyResolver = new ApiGatewayApplication().ipKeyResolver();

	@Test
	void resolvesClientIpAddress() {
		var exchange = MockServerWebExchange.from(
				MockServerHttpRequest.get("/").remoteAddress(new InetSocketAddress("192.0.2.10", 1234)));

		StepVerifier.create(keyResolver.resolve(exchange))
				.expectNext("192.0.2.10")
				.verifyComplete();
	}

	@Test
	void returnsEmptyWhenRemoteAddressIsUnavailable() {
		var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/"));

		StepVerifier.create(keyResolver.resolve(exchange))
				.verifyComplete();
	}
}
