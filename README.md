# Buy-01 — E-Commerce Microservices Platform

A full-stack e-commerce marketplace built with **Spring Boot microservices** and **Angular**, featuring role-based access control, image management, and event-driven architecture.

## 🏗️ Architecture

```
┌──────────────┐     ┌──────────────────┐     ┌─────────────────┐
│   Angular    │────▶│   API Gateway    │────▶│ Discovery Server│
│(dynamic/4200)│     │   (8443 HTTPS)   │     │   (Eureka 8761) │
└──────────────┘     └──────┬───────────┘     └─────────────────┘
                            │
              ┌─────────────┼─────────────┐
              ▼             ▼             ▼
     ┌──────────────┐ ┌──────────────┐ ┌──────────────┐
     │ User Service │ │Product Service│ │Media Service │
     │   (8081)     │ │   (8082)     │ │   (8083)     │
     └──────┬───────┘ └──────┬───────┘ └──────┬───────┘
            │                │                │
            ▼                ▼                ▼
     ┌──────────────────────────────────────────────┐
     │              MongoDB (27017)                  │
     └──────────────────────────────────────────────┘
                         │
     ┌──────────────────────────────────────────────┐
     │           Apache Kafka (9092)                 │
     └──────────────────────────────────────────────┘
```

## 📦 Services

| Service | Port | Description |
|---------|------|-------------|
| **Discovery Service** | 8761 | Eureka Service Registry |
| **API Gateway** | 8443 | Routes, CORS, JWT validation (HTTPS) |
| **User Service** | 8081 | Auth, profiles, roles (CLIENT/SELLER) |
| **Product Service** | 8082 | Product CRUD, ownership enforcement |
| **Media Service** | 8083 | Image upload/download, validation |
| **Angular Frontend** | 4200 / Dynamic | SPA with Material UI |

## 🚀 Quick Start

### Prerequisites

- **Java 21+**
- **Maven 3.9+**
- **Node.js 18+** & **Angular CLI 17+**
- **MongoDB** (running on port 27017)
- **Apache Kafka** (optional, running on port 9092)

### Option 1: Docker Compose (Recommended)

```bash
docker-compose up -d
```

This starts all services including MongoDB and Kafka.

### Option 2: Run Locally

#### 1. Start Infrastructure

```bash
# Start MongoDB
mongod --dbpath /path/to/data

# Start Kafka (optional)
# Follow Kafka quickstart guide
```

#### 2. Start Backend Services (in order)

```bash
# Terminal 1 - Discovery Service
cd backend/discovery-service
mvn spring-boot:run

# Terminal 2 - API Gateway
cd backend/api-gateway
mvn spring-boot:run

# Terminal 3 - User Service
cd backend/user-service
mvn spring-boot:run

# Terminal 4 - Product Service
cd backend/product-service
mvn spring-boot:run

# Terminal 5 - Media Service
cd backend/media-service
mvn spring-boot:run
```

#### 3. Start Frontend

```bash
cd frontend
npm install
ng serve
```

Open http://localhost:4200 (or the port dynamically assigned if 4200 is busy).

> [!IMPORTANT]
> **HTTPS self-signed certificate exception**: Since the backend runs on HTTPS with a self-signed certificate, you **MUST** open `https://localhost:8443/actuator/health` in your browser first and accept the warning (e.g. click "Proceed to localhost (unsafe)" or "Accept the Risk and Continue") to allow the frontend to request the backend APIs successfully.

## 🔑 API Endpoints

### User Service

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/auth/register` | Public | Register (CLIENT\|SELLER) |
| POST | `/api/auth/login` | Public | Login → JWT token |
| GET | `/api/me` | Auth | Get current profile |
| PUT | `/api/me` | Auth | Update profile |

### Product Service

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/api/products` | Public | List all products |
| GET | `/api/products/{id}` | Public | Get product by ID |
| POST | `/api/products` | SELLER | Create product |
| PUT | `/api/products/{id}` | SELLER (owner) | Update product |
| DELETE | `/api/products/{id}` | SELLER (owner) | Delete product |

### Media Service

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/media/images` | SELLER | Upload image (≤2MB, image/*) |
| GET | `/api/media/images/{id}` | Public | Serve image |
| DELETE | `/api/media/images/{id}` | SELLER (owner) | Delete image |

## 🔐 Security

- **HTTPS/SSL Enabled**: Gateway serves HTTPS on port 8443
- **JWT Authentication**: Tokens generated on login, validated at gateway
- **Password Hashing**: BCrypt with salt
- **Role-Based Access**: CLIENT (browse), SELLER (manage products/media)
- **Ownership Checks**: Sellers can only modify their own products/images
- **CORS**: Configured at gateway to allow local origins dynamically (`http://localhost:*`)
- **Input Validation**: MIME type checking + content sniffing for uploads
- **File Size Limit**: 2MB maximum for image uploads

## 🎨 Frontend Features

- **Auth Pages**: Sign-in/Sign-up with role selection
- **Seller Dashboard**: Product CRUD with image drag-and-drop upload
- **Product Listing**: Public grid view with loading skeletons
- **Media Manager**: Upload, view, delete images
- **Profile Page**: Edit user profile
- **Route Guards**: AuthGuard, SellerGuard, GuestGuard
- **HTTP Interceptors**: Automatic JWT attachment, 401 handling
- **Reactive Forms**: With inline validation messages
- **Responsive Design**: Mobile-first approach

## 🧪 Kafka Events

| Topic | Producer | Triggered By |
|-------|----------|--------------|
| `user-registered` | User Service | New user registration |
| `product-created` | Product Service | New product creation |
| `image-uploaded` | Media Service | Image upload |

## 📁 Project Structure

```
buy-01/
├── backend/
│   ├── discovery-service/    # Eureka Server
│   ├── api-gateway/          # Spring Cloud Gateway
│   ├── user-service/         # Auth, Users, Profiles
│   ├── product-service/      # Product CRUD
│   └── media-service/        # Image upload/serve
│       └── src/main/resources/api-gateway.p12  # Gateway keystore
├── frontend/                 # Angular 17 SPA
│   └── src/app/
│       ├── components/       # UI Components
│       ├── services/         # HTTP Services
│       ├── guards/           # Route Guards
│       ├── interceptors/     # HTTP Interceptors
│       └── models/           # TypeScript Interfaces
│   └── src/environments/     # Environment configurations
├── docker-compose.yml        # Docker orchestration
└── README.md
```

## 📊 Health Checks

All services expose Actuator health endpoints:
https://localhost:8443/actuator/health

```
GET http://localhost:8761/actuator/health  # Discovery
GET https://localhost:8443/actuator/health # Gateway (HTTPS)
GET http://localhost:8081/actuator/health  # User Service
GET http://localhost:8082/actuator/health  # Product Service
GET http://localhost:8083/actuator/health  # Media Service
```
