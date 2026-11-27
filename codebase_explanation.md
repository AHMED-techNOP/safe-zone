# Buy-01 — Full Codebase Explanation

## 1. High-Level Architecture

Buy-01 is an **e-commerce marketplace** built as a **microservices** application. It has two main parts:

```mermaid
graph TB
    subgraph Frontend["Frontend (Angular)"]
        A[Browser - Angular 18+]
    end

    subgraph Gateway["API Gateway :8443"]
        B[Spring Cloud Gateway]
        C[JwtAuthFilter]
    end

    subgraph Services["Backend Microservices"]
        D[User Service :8081]
        E[Product Service :8082]
        F[Media Service :8083]
    end

    subgraph Infrastructure
        G[Eureka Discovery :8761]
        H[MongoDB :27017]
        I[Kafka + Zookeeper]
    end

    A -->|HTTPS| B
    B --> C
    C -->|routes /api/auth, /api/me, /api/users| D
    C -->|routes /api/products| E
    C -->|routes /api/media| F
    D & E & F -->|register & discover| G
    D -->|buy01_users DB| H
    E -->|buy01_products DB| H
    F -->|buy01_media DB| H
    D & E & F -->|publish events| I
```

> [!IMPORTANT]
> Every HTTP request from the frontend goes through the **API Gateway** first. The gateway handles SSL, JWT validation, and routing to the correct microservice.

---

## 2. Infrastructure (Docker Compose)

All services are orchestrated via [`docker-compose.yml`](file:///Users/mac/Desktop/buy-01/docker-compose.yml). Here's what each container does:

| Container | Image | Port | Purpose |
|---|---|---|---|
| `mongodb` | `mongo:7.0` | 27017 | Database for all 3 services (separate DBs) |
| `zookeeper` | `cp-zookeeper:7.5.0` | 2181 | Coordinates Kafka brokers |
| `kafka` | `cp-kafka:7.5.0` | 9092 | Event streaming / messaging between services |
| `discovery-service` | Custom Spring Boot | 8761 | Eureka — service registry for discovery |
| `api-gateway` | Custom Spring Boot | 8443 | Single entry point, SSL, JWT filter, routing |
| `user-service` | Custom Spring Boot | 8081 | Auth + user management |
| `product-service` | Custom Spring Boot | 8082 | Product CRUD |
| `media-service` | Custom Spring Boot | 8083 | Image upload/storage/serving |

---

## 3. Backend — Service by Service

### 3.1 Discovery Service (Eureka)

- **What**: A **Netflix Eureka** server
- **Why**: Each microservice registers itself here. The API Gateway uses `lb://user-service` (load-balanced) URIs to find services dynamically instead of hardcoding IP addresses
- **How it works**: When user-service starts, it tells Eureka "I'm alive at 192.168.x.x:8081". The gateway asks Eureka "where is user-service?" and Eureka replies with the address

---

### 3.2 API Gateway (`:8443`)

**Files**: [`application.yml`](file:///Users/mac/Desktop/buy-01/backend/api-gateway/src/main/resources/application.yml) · [`JwtAuthFilter.java`](file:///Users/mac/Desktop/buy-01/backend/api-gateway/src/main/java/com/buy01/gateway/filter/JwtAuthFilter.java)

The gateway is the **single entry point** for the frontend. It does 3 things:

#### a) SSL Termination
Runs on port `8443` with a PKCS12 certificate → all frontend traffic is HTTPS.

#### b) Route Requests
Maps `/api/*` paths to the correct service:

| Frontend calls | Gateway routes to |
|---|---|
| `/api/auth/**` | → `user-service` `/auth/**` |
| `/api/me` | → `user-service` `/me` |
| `/api/users/**` | → `user-service` `/users/**` |
| `/api/products/**` | → `product-service` `/products/**` |
| `/api/media/**` | → `media-service` `/media/**` |

The `StripPrefix=1` filter removes `/api` before forwarding (e.g., `/api/products` → `/products`).

#### c) JWT Authentication (the most important part)

[`JwtAuthFilter`](file:///Users/mac/Desktop/buy-01/backend/api-gateway/src/main/java/com/buy01/gateway/filter/JwtAuthFilter.java) runs on **every request**:

```
Request arrives → Has Authorization header?
  ├── YES → Validate JWT token
  │     ├── Valid → Extract userId, role, username from token
  │     │          → Add X-User-Id, X-User-Role, X-User-Name headers
  │     │          → Forward to target service
  │     └── Invalid → Return 401
  └── NO → Is it a public path? (login, register, GET products)
        ├── YES → Forward without auth
        └── NO → Return 401
```

> [!TIP]
> This is how the backend services know **who** is making the request. They never see the JWT token directly — they receive `X-User-Id` and `X-User-Role` headers injected by the gateway.

---

### 3.3 User Service (`:8081`)

**File structure**:
```
user-service/
└── src/main/java/com/buy01/userservice/
    ├── UserServiceApplication.java        ← Spring Boot entry point
    ├── config/
    │   ├── SecurityConfig.java            ← BCrypt encoder, stateless sessions
    │   └── KafkaConfig.java               ← Creates "user-registered" topic
    ├── controller/
    │   └── UserController.java            ← REST endpoints
    ├── service/
    │   └── UserService.java               ← Business logic
    ├── model/
    │   └── User.java                      ← MongoDB document
    ├── dto/
    │   ├── RegisterRequest.java
    │   ├── LoginRequest.java
    │   ├── UpdateProfileRequest.java
    │   ├── AuthResponse.java
    │   └── UserResponse.java
    ├── repository/
    │   └── UserRepository.java            ← MongoDB queries
    ├── security/
    │   └── JwtUtil.java                   ← JWT creation & validation
    └── exception/
        ├── AccountNotFoundException.java
        ├── AuthenticationFailedException.java
        ├── IdentityConflictException.java
        └── AccessForbiddenException.java
```

#### How [`UserService.java`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/main/java/com/buy01/userservice/service/UserService.java) works, method by method:

| Method | What it does |
|---|---|
| [`register()`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/main/java/com/buy01/userservice/service/UserService.java#L30-L49) | Checks username/email unique → hashes password with BCrypt → saves to MongoDB → **publishes Kafka event** → generates JWT → returns token |
| [`login()`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/main/java/com/buy01/userservice/service/UserService.java#L51-L61) | Finds user by username → verifies password matches hash → generates JWT → returns token |
| [`getProfile()`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/main/java/com/buy01/userservice/service/UserService.java#L63-L65) | Fetches user by ID from MongoDB → returns without password |
| [`updateProfile()`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/main/java/com/buy01/userservice/service/UserService.java#L67-L90) | Updates only the fields that changed (username, email, name, avatar) → checks uniqueness for username/email |
| [`deleteUser()`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/main/java/com/buy01/userservice/service/UserService.java#L102-L107) | Removes user from MongoDB |

#### The [`User`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/main/java/com/buy01/userservice/model/User.java) model:
```java
@Document(collection = "users")   // ← stored in MongoDB "users" collection
public class User {
    @Id     private String id;         // MongoDB auto-generated
    @Indexed(unique=true) private String username;
    @Indexed(unique=true) private String email;
    private String password;           // BCrypt hashed
    private String name;
    private Role role;                 // CLIENT or SELLER
    private String avatarUrl;          // Points to a media ID
}
```

#### [`JwtUtil`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/main/java/com/buy01/userservice/security/JwtUtil.java) — JWT Token Generation:
- Uses **HMAC-SHA** signing with a Base64-encoded secret key
- Token contains: `sub` (userId), `username`, `role`, `exp` (expiry)
- Both the **gateway** and the **user-service** share the same secret key so the gateway can verify tokens

---

### 3.4 Product Service (`:8082`)

[`ProductService.java`](file:///Users/mac/Desktop/buy-01/backend/product-service/src/main/java/com/buy01/productservice/service/ProductService.java) — manages product CRUD:

| Method | What it does |
|---|---|
| `getAllProducts()` | Lists all products (public, no auth needed) |
| `getProductsBySeller()` | Lists products for a specific seller |
| `createProduct()` | Creates product tied to sellerId → **publishes Kafka event** |
| `updateProduct()` | Updates product, but **verifies seller ownership** first |
| `deleteProduct()` | Deletes product, **verifies seller ownership** first |
| `addImageUrl()` / `removeImageUrl()` | Manages the image URLs array on a product |

> [!NOTE]
> The `verifySellerOwnership()` check ensures a seller can only modify/delete **their own** products. The `sellerId` comes from the `X-User-Id` header that the gateway injected.

---

### 3.5 Media Service (`:8083`)

[`MediaService.java`](file:///Users/mac/Desktop/buy-01/backend/media-service/src/main/java/com/buy01/mediaservice/service/MediaService.java) — handles image uploads and serving:

| Method | What it does |
|---|---|
| `storeImage()` | Validates file → generates unique name → saves to disk → saves metadata to MongoDB → **publishes Kafka event** |
| `fetchImageBytes()` | Reads image file from disk and returns raw bytes |
| `listByProduct()` | Returns all images for a product |
| `listBySeller()` | Returns all images uploaded by a seller |
| `removeImage()` | Checks ownership → deletes file from disk → deletes from MongoDB |

Images are stored **on the filesystem** (in a Docker volume `media_uploads`), while **metadata** (filename, size, content type, seller/product associations) is in MongoDB.

---

## 4. Where and Why Kafka Is Used

```mermaid
graph LR
    subgraph Producers
        US[User Service]
        PS[Product Service]
        MS[Media Service]
    end

    subgraph Kafka Topics
        T1["user-registered"]
        T2["product-created"]
        T3["image-uploaded"]
    end

    US -->|"new user signs up"| T1
    PS -->|"seller creates product"| T2
    MS -->|"image uploaded"| T3
```

### Kafka Topics & Their Purpose:

| Topic | Published By | When | Payload Example |
|---|---|---|---|
| `user-registered` | User Service | After a new user registers | `{"userId":"abc123","username":"john","role":"SELLER"}` |
| `product-created` | Product Service | After a seller creates a product | `{"productId":"xyz789","sellerId":"abc123","name":"Laptop"}` |
| `image-uploaded` | Media Service | After an image is stored | `{"mediaId":"img456","sellerId":"abc123","productId":"xyz789"}` |

### How Kafka works here:

1. Each service has a `KafkaTemplate<String, String>` injected (Spring's Kafka integration)
2. When something important happens (registration, product creation, image upload), the service **publishes a JSON message** to a topic
3. The publishing is **fire-and-forget** — wrapped in try/catch so if Kafka is down, the main operation still succeeds (you see `log.warn("Kafka event skipped")`)

### Current Kafka usage is **event-driven notification**:

> [!NOTE]
> Right now, your Kafka setup is primarily for **event publishing** (producers). The events are published but there aren't visible **consumers** reading these topics in the current code. This architecture is ready for future features like:
> - **Analytics/Dashboard service** consuming `product-created` events to track stats
> - **Notification service** consuming `user-registered` to send welcome emails
> - **Search indexing** consuming product/media events to update an Elasticsearch index
> - **Cascade deletes** — when a user is deleted, consuming the event to delete their products and media

### Key Kafka files:

| File | What it does |
|---|---|
| [`KafkaConfig.java`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/main/java/com/buy01/userservice/config/KafkaConfig.java) | Creates the `user-registered` topic on startup |
| [`UserService.java:128-138`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/main/java/com/buy01/userservice/service/UserService.java#L128-L138) | Publishes to `user-registered` topic |
| [`ProductService.java:108-118`](file:///Users/mac/Desktop/buy-01/backend/product-service/src/main/java/com/buy01/productservice/service/ProductService.java#L108-L118) | Publishes to `product-created` topic |
| [`MediaService.java:100-109`](file:///Users/mac/Desktop/buy-01/backend/media-service/src/main/java/com/buy01/mediaservice/service/MediaService.java#L100-L109) | Publishes to `image-uploaded` topic |

---

## 5. Frontend (Angular)

### File Organization:

```
frontend/src/app/
├── app.routes.ts                 ← All page routes
├── app.config.ts                 ← Angular providers setup
├── app.component.ts              ← Root component
├── components/
│   ├── navbar/                   ← Top navigation bar
│   ├── login/                    ← Login page
│   ├── register/                 ← Registration page
│   ├── profile/                  ← User profile editing
│   ├── product-list/             ← Browse all products (public)
│   ├── product-detail/           ← Single product view
│   ├── product-form/             ← Create/edit product (sellers)
│   ├── seller-dashboard/         ← Seller stats/overview
│   ├── media-manager/            ← Upload/manage images (sellers)
│   ├── toast/                    ← Notification popups
│   └── not-found/                ← 404 page
├── services/
│   ├── auth.service.ts           ← Login/register/session/JWT
│   ├── product.service.ts        ← Product API calls
│   ├── media.service.ts          ← Image API calls
│   └── toast.service.ts          ← Toast notification state
├── interceptors/
│   └── auth.interceptor.ts       ← Attaches JWT to every request
├── guards/
│   └── auth.guard.ts             ← Route protection (authGuard, sellerGuard, guestGuard)
└── models/
    └── models.ts                 ← TypeScript interfaces
```

### How the Frontend Authentication Flow Works:

```mermaid
sequenceDiagram
    participant User
    participant Angular as Angular App
    participant LS as localStorage
    participant Gateway as API Gateway
    participant UserSvc as User Service

    User->>Angular: Enters username + password
    Angular->>Gateway: POST /api/auth/login
    Gateway->>UserSvc: POST /auth/login (public path, no JWT needed)
    UserSvc->>UserSvc: Verify password with BCrypt
    UserSvc->>UserSvc: Generate JWT token
    UserSvc-->>Gateway: {token, userId, role, ...}
    Gateway-->>Angular: {token, userId, role, ...}
    Angular->>LS: Store session as JSON

    Note over Angular: On every subsequent request...

    Angular->>Angular: auth.interceptor adds "Authorization: Bearer <token>"
    Angular->>Gateway: GET /api/me (with Bearer token)
    Gateway->>Gateway: JwtAuthFilter validates token
    Gateway->>Gateway: Extracts userId → adds X-User-Id header
    Gateway->>UserSvc: GET /me (with X-User-Id header)
    UserSvc-->>Angular: User profile data
```

### Key Frontend Services:

#### [`AuthService`](file:///Users/mac/Desktop/buy-01/frontend/src/app/services/auth.service.ts)
- Manages the **session** (login/register/logout)
- Stores auth response in `localStorage` (token + user info)
- Uses a `BehaviorSubject` so components can **reactively** subscribe to auth state changes
- Validates tokens client-side by decoding the JWT payload and checking the `exp` claim

#### [`auth.interceptor.ts`](file:///Users/mac/Desktop/buy-01/frontend/src/app/interceptors/auth.interceptor.ts)
- An **HTTP interceptor** that runs on **every** outgoing request
- If the user has a JWT token, it adds `Authorization: Bearer <token>` header
- If any response returns `401`, it auto-logs the user out and shows a toast

#### Route Guards ([`auth.guard.ts`](file:///Users/mac/Desktop/buy-01/frontend/src/app/guards/auth.guard.ts))
- `authGuard` — requires logged-in user (used on `/profile`)
- `sellerGuard` — requires SELLER role (used on `/dashboard`, `/media`)
- `guestGuard` — only for non-logged-in users (used on `/login`, `/register`)

---

## 6. Complete Request Flow Example

Here's what happens when a **seller creates a product**:

```
1. Seller fills out product form in Angular
2. Angular sends POST /api/products with Bearer token
3. API Gateway receives it:
   a. JwtAuthFilter validates the JWT
   b. Extracts userId="abc123", role="SELLER"
   c. Adds X-User-Id and X-User-Role headers
   d. Routes to product-service, strips /api prefix
4. Product Service receives POST /products:
   a. Reads X-User-Id header → sellerId = "abc123"
   b. Creates Product document in MongoDB (buy01_products DB)
   c. Publishes {"productId":"...","sellerId":"abc123"} to Kafka "product-created" topic
   d. Returns ProductResponse JSON
5. Response flows back through gateway to Angular
6. Angular updates the UI
```

---

## 7. Technology Summary

| Layer | Technology | Purpose |
|---|---|---|
| Frontend | **Angular 18+** (TypeScript) | SPA with components, services, routing |
| API Gateway | **Spring Cloud Gateway** | Routing, SSL, JWT validation |
| Service Discovery | **Netflix Eureka** | Dynamic service lookup |
| Backend Services | **Spring Boot 3** (Java) | REST APIs, business logic |
| Database | **MongoDB 7.0** | Document store (3 separate DBs) |
| Messaging | **Apache Kafka** | Async event publishing between services |
| Authentication | **JWT (JJWT library)** | Stateless auth tokens |
| Password Hashing | **BCrypt** | Secure password storage |
| Code Generation | **Lombok** | `@Data`, `@Builder`, `@RequiredArgsConstructor` |
| Containerization | **Docker Compose** | Orchestrates all services |
