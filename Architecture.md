
# Tomato Live – System Architecture

## 1. Project Overview

Tomato Live is a real-time food ordering and delivery platform designed to connect customers, restaurants, and delivery riders.

The system provides:
- Secure authentication and role-based authorization.
- Restaurant and food menu management.
- Order creation and lifecycle management.
- Rider assignment and offer management.
- Real-time rider location tracking.
- Payment webhook verification.
- AI-powered capabilities.

The backend follows a layered architecture using Spring Boot and PostgreSQL.

---

## 2. High-Level Architecture

```mermaid
flowchart TD
    C[Customer] --> FE[React Frontend]
    R[Restaurant] --> FE
    D[Delivery Rider] --> FE
    A[Admin] --> FE

    FE --> API[Spring Boot REST API]

    API --> SEC[JWT Security]
    SEC --> CTRL[Controllers]
    CTRL --> SVC[Service Layer]

    SVC --> REPO[Repository Layer]
    REPO --> DB[(Neon PostgreSQL)]

    SVC --> WS[WebSocket]
    WS --> FE

    SVC --> AI[AI Integration]
    API --> PAY[Payment Webhook]
```

---

## 3. Technology Stack

| Component | Technology |
|---|---|
| Backend | Java 23 |
| Framework | Spring Boot |
| Database | PostgreSQL |
| ORM | Spring Data JPA / Hibernate |
| Authentication | JWT |
| Real-time Communication | WebSocket |
| Frontend | React + Vite |
| Build Tool | Maven |
| AI Integration | Spring AI / Gemini |
| Backend Hosting | Render |
| Database Hosting | Neon |

---

## 4. Backend Architecture

The backend follows a layered architecture.

### 4.1 Controller Layer

Responsible for:
- Handling HTTP requests.
- Validating incoming request data.
- Calling appropriate services.
- Returning API responses.

### 4.2 Service Layer

Contains the business logic.

Responsibilities include:
- Creating and managing orders.
- Restaurant and food item operations.
- Rider assignment.
- Order status transitions.
- Payment webhook processing.
- Business rule enforcement.

### 4.3 Repository Layer

Uses Spring Data JPA to communicate with PostgreSQL.

Responsibilities:
- Saving entities.
- Retrieving records.
- Updating database information.
- Executing custom queries.

### 4.4 Entity Layer

Represents the application's database models.

### 4.5 DTO Layer

Data Transfer Objects are used to transfer data between the API and application layers without unnecessarily exposing internal entity structures.

---

## 5. Core Database Entities

The following entities represent the major domain components.

| Entity | Responsibility |
|---|---|
| Customer | Customer information |
| UserRole | Role and authorization information |
| Restaurant | Restaurant details and location |
| FoodItem | Menu items, prices and availability |
| Order | Order information and status |
| OrderItem | Individual items inside an order |
| Rider | Delivery rider information and location |
| RiderOffer | Rider assignment offers and their lifecycle |

Payment-related webhook records, if persisted, support payment event processing.

### Relationship Overview

```mermaid
erDiagram
    RESTAURANT ||--o{ FOOD_ITEM : offers
    RESTAURANT ||--o{ ORDER : receives
    ORDER ||--o{ ORDER_ITEM : contains
    CUSTOMER ||--o{ ORDER : places
    RIDER ||--o{ RIDER_OFFER : receives
    ORDER ||--o{ RIDER_OFFER : generates
```

---

## 6. Order Management Flow

The order lifecycle is managed through backend business logic.

```mermaid
flowchart TD
    A[Customer selects restaurant] --> B[Select food items]
    B --> C[Create order]
    C --> D[Validate order]
    D --> E[Save order]
    E --> F[Order accepted / processing]
    F --> G[Prepare order]
    G --> H[Assign delivery rider]
    H --> I[Pickup]
    I --> J[Out for delivery]
    J --> K[Delivered]
```

Order status updates are handled through service-layer operations.

The backend is responsible for maintaining order consistency and validating status changes.

---

## 7. Rider Dispatch Architecture

Tomato Live includes a rider dispatch mechanism.

### Dispatch Process

1. A delivery request is generated for an order.
2. Eligible available riders are identified.
3. Rider offers are generated.
4. The selected rider can accept or reject an offer.
5. Expired offers can be handled by the dispatch lifecycle.
6. Another eligible rider can be considered when reassignment is required.

### Dispatch Flow

```mermaid
flowchart TD
    A[Order ready for dispatch] --> B[Find available riders]
    B --> C{Eligible rider found?}
    C -- No --> D[Wait / Retry]
    C -- Yes --> E[Create rider offer]
    E --> F{Rider response}
    F -- Accepted --> G[Assign rider]
    F -- Rejected --> H[Try another rider]
    F -- Expired --> H
    G --> I[Delivery tracking]
```

The dispatch radius is configurable through:

`dispatch.radius-km`

---

## 8. Real-Time Location Tracking

WebSocket is used for real-time rider location updates.

### WebSocket Configuration

| Configuration | Value |
|---|---|
| Connection Endpoint | `/ws` |
| Application Prefix | `/app` |
| Message Broker Prefix | `/topic` |
| Location Destination | `/app/location` |
| Order Tracking Topic | `/topic/orders/{orderId}/location` |

### Location Update Flow

```mermaid
sequenceDiagram
    participant Rider
    participant WS as WebSocket Server
    participant Service as Rider Service
    participant Customer

    Rider->>WS: Send location update
    WS->>Service: Update rider location
    Service-->>WS: Updated location
    WS->>Customer: Broadcast location
    Customer->>Customer: Update map position
```

This allows customers to receive live rider location updates without repeatedly polling the REST API.

---

## 9. Authentication and Security

JWT-based authentication is used to secure application endpoints.

### Authentication Flow

```mermaid
sequenceDiagram
    participant User
    participant API
    participant Auth as Authentication Service

    User->>API: Login credentials
    API->>Auth: Validate credentials
    Auth-->>API: Generate JWT
    API-->>User: Return access token
    User->>API: Request with Bearer token
    API->>Auth: Validate token
    Auth-->>API: Authorization result
    API-->>User: Protected resource
```

Security responsibilities:
- JWT-based authentication.
- Role-based authorization.
- Protected API endpoints.
- Secure handling of credentials.
- Environment-based secret configuration.

---

## 10. Payment Webhook Architecture

Payment webhook processing is designed to verify incoming payment events.

### Processing Flow

1. Receive payment provider webhook.
2. Validate the webhook signature.
3. Verify the event payload.
4. Process the corresponding payment event.
5. Prevent duplicate processing where idempotency is implemented.
6. Update the relevant payment/order state.

The webhook secret is configured using:

`PAYMENT_WEBHOOK_SECRET`

---

## 11. AI Integration

The backend integrates AI functionality through Spring AI and Google's Gemini model.

The AI integration is configured using:

- Model: `gemini-2.5-flash`
- API key: `GEMINI_API_KEY`

AI functionality is kept separate from the core order-processing flow so that essential operations can remain independent of AI service availability.

---

## 12. Deployment Architecture

```mermaid
flowchart TD
    USER[Users] --> FRONTEND[React Frontend Hosting]
    FRONTEND --> RENDER[Render - Spring Boot Backend]
    RENDER --> NEON[(Neon PostgreSQL)]
    RENDER --> GEMINI[Google Gemini API]
    RENDER --> CLIENT[WebSocket Clients]
```

### Deployment Components

| Component | Hosting |
|---|---|
| Backend | Render |
| Database | Neon PostgreSQL |
| Frontend | Separate frontend hosting |
| AI Service | Google Gemini API |

### Environment Variables

| Variable | Purpose |
|---|---|
| `DB_URL` | PostgreSQL JDBC connection URL |
| `DB_USERNAME` | Database username |
| `DB_PASSWORD` | Database password |
| `JWT_SECRET_BASE64` | JWT signing secret |
| `GEMINI_API_KEY` | Gemini API key |
| `PAYMENT_WEBHOOK_SECRET` | Webhook signature secret |
| `PORT` | Hosting platform port |

Secrets must never be committed to GitHub.

---

## 13. Scalability and Performance Considerations

The system is designed with scalability as an important engineering goal.

Potential improvements include:

- Database indexing for frequently queried fields.
- Pagination for large API responses.
- Efficient database connection management.
- Transaction management for critical operations.
- Asynchronous processing for suitable background tasks.
- WebSocket-based live updates.
- Horizontal backend scaling.
- Redis-based caching or distributed coordination where required.
- Load testing and performance monitoring.

### Target Scale

The project targets support for approximately 50,000 users.

This is a design target, not a verified concurrency or throughput benchmark. Actual capacity must be established through load testing and infrastructure evaluation.

---

## 14. Future Improvements

- Advanced rider allocation algorithms.
- Distributed caching.
- Message queue integration.
- Automated retry mechanisms.
- Improved observability and monitoring.
- CI/CD pipeline.
- Automated integration and load testing.
- Advanced analytics dashboard.

---

## 15. Conclusion

Tomato Live demonstrates a modular food delivery backend with secure authentication, order management, rider dispatch, real-time location tracking, and AI integration.

Its layered architecture separates API handling, business logic, persistence, and real-time communication, providing a foundation for further development and scalability.
