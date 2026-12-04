package com.buy01.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.util.List;

@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String method = request.getMethod().name();
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        // If an Authorization header is provided, strictly validate it
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            try {
                String token = authHeader.substring(7);
                Claims claims = validateToken(token);

                // Propagate user info downstream
                ServerHttpRequest modifiedRequest = request.mutate()
                        .header("X-User-Id", claims.getSubject())
                        .header("X-User-Role", claims.get("role", String.class))
                        .header("X-User-Name", claims.get("username", String.class))
                        .build();

                return chain.filter(exchange.mutate().request(modifiedRequest).build());
            } catch (Exception e) {
                // Modified or expired token
                exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                return exchange.getResponse().setComplete();
            }
        }

        // Allow public paths only if no invalid authorization header was supplied
        if (isPublicPath(path, method)) {
            return chain.filter(exchange);
        }

        // Protected endpoint and no Authorization header -> 401
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    private boolean isPublicPath(String path, String method) {
        // Auth endpoints are always public
        if (path.startsWith("/api/auth/")) return true;

        // Actuator health endpoint is public
        if (path.contains("/actuator")) return true;

        // Only allow GET for general catalog and individual product detail (not seller lists)
        if ("GET".equals(method)) {
            if ("/api/products".equals(path) || path.matches("^/api/products/[a-zA-Z0-9_-]+$")) {
                return true;
            }
            // Allow public GET requests for uploaded image assets
            if (path.matches("^/api/media/images/[a-zA-Z0-9_-]+$")) {
                return true;
            }
        }

        return false;
    }

    private Claims validateToken(String token) {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
