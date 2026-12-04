package com.buy01.gateway.filter;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class JwtAuthFilterTest {

    private static final String TEST_SECRET =
            "dGhpcyBpcyBhIHZlcnkgc2VjdXJlIHNlY3JldCBrZXkgZm9yIGJ1eTAxIGp3dCB0b2tlbnMgMjAyNA==";

    private JwtAuthFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthFilter();
        ReflectionTestUtils.setField(filter, "jwtSecret", TEST_SECRET);
    }

    @Test
    void allowsPublicAuthPathWithoutToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/auth/login").build());
        GatewayFilterChain chain = ex -> Mono.empty();

        filter.filter(exchange, chain).block();

        assertNull(exchange.getResponse().getStatusCode());
    }

    @Test
    void allowsPublicCatalogGetRequests() {
        MockServerWebExchange products = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/products").build());
        MockServerWebExchange singleProduct = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/products/abc123").build());
        MockServerWebExchange image = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/media/images/img_1").build());
        MockServerWebExchange actuator = MockServerWebExchange.from(
                MockServerHttpRequest.get("/actuator/health").build());
        GatewayFilterChain chain = ex -> Mono.empty();

        filter.filter(products, chain).block();
        filter.filter(singleProduct, chain).block();
        filter.filter(image, chain).block();
        filter.filter(actuator, chain).block();

        assertNull(products.getResponse().getStatusCode());
        assertNull(singleProduct.getResponse().getStatusCode());
        assertNull(image.getResponse().getStatusCode());
        assertNull(actuator.getResponse().getStatusCode());
    }

    @Test
    void rejectsProtectedPathWithoutToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/me").build());
        GatewayFilterChain chain = ex -> Mono.empty();

        filter.filter(exchange, chain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    void rejectsInvalidBearerTokenEvenOnPublicPath() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token")
                        .build());
        GatewayFilterChain chain = ex -> Mono.empty();

        filter.filter(exchange, chain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    void propagatesUserHeadersOnValidToken() {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        String token = Jwts.builder()
                .subject("user-42")
                .claim("role", "SELLER")
                .claim("username", "alice")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key)
                .compact();

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .build());

        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertNotNull(forwarded.get());
        assertEquals("user-42", forwarded.get().getRequest().getHeaders().getFirst("X-User-Id"));
        assertEquals("SELLER", forwarded.get().getRequest().getHeaders().getFirst("X-User-Role"));
        assertEquals("alice", forwarded.get().getRequest().getHeaders().getFirst("X-User-Name"));
        assertEquals(-1, filter.getOrder());
    }
}

