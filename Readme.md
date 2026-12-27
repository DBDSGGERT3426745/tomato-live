
# Tomato Live

A real-time food ordering and delivery platform built with Spring Boot, PostgreSQL, and React. Tomato Live brings together customers, restaurants, and delivery riders through an API-driven application with order management, rider dispatch, and live delivery tracking.

> **Project status:** Core backend functionality has been implemented and is undergoing deployment and integration testing. Update this section as frontend integration and production verification are completed.

## Features

- **Authentication and authorization:** JWT-based authentication with role-oriented access.
- **Restaurant discovery:** Retrieve restaurant information through the backend API.
- **Menu management:** Restaurant-linked food items and item availability updates.
- **Order management:** Create orders, retrieve order information, and update order status.
- **Rider dispatch:** Find eligible available riders and issue delivery offers.
- **Offer lifecycle:** Expire unanswered rider offers and continue dispatching to another eligible rider.
- **Live rider tracking:** WebSocket-based rider location updates and order-specific location broadcasts.
- **Payment webhook handling:** Verify webhook signatures and handle processed/duplicate payment events.
- **AI capability:** AI-related functionality is part of the project; consult the implementation and configuration before enabling it in a new environment.

## Technology Stack

| Layer | Technology |
|---|---|
| Backend | Java, Spring Boot |
| Persistence | Spring Data JPA, Hibernate |
| Database | PostgreSQL |
| Authentication | JWT |
| Real-time communication | WebSocket |
| Frontend | React, Vite |
| Build | Maven |
| Backend hosting | Render |
| Database hosting | Neon PostgreSQL |

## Repository Structure

The repository is organized into a Spring Boot backend and a React frontend:

```text
tomato-live/
├── src/
│   └── main/
│       ├── java/com/tomato_live/tomato_live/
│       │   ├── controller/
│       │   ├── service/
│       │   ├── repository/
│       │   ├── entity/
│       │   ├── Dto/
│       │   └── config/
│       └── resources/
├── tomato-live-frontend/
│   ├── src/
│   ├── public/
│   └── package.json
├── pom.xml
└── README.md
```

Exact package and folder contents may evolve as the project develops.

## Prerequisites

Install the following before running the project locally:

- Java version compatible with the project's `pom.xml` (the project has been developed with Java 23).
- Maven, or use the Maven Wrapper if one is included.
- PostgreSQL database, local or hosted (for example, Neon).
- Node.js and npm for the React frontend.

## Backend Setup

1. Clone the repository:

   ```bash
   git clone <YOUR_GITHUB_REPOSITORY_URL>
   cd tomato-live
   ```

2. Configure the database environment variables. Do not commit database credentials.

   | Variable | Description |
      |---|---|
   | `DB_URL` | JDBC PostgreSQL connection URL |
   | `DB_USERNAME` | PostgreSQL role/user |
   | `DB_PASSWORD` | PostgreSQL password |

   Example URL format:

   ```text
   jdbc:postgresql://<HOST>/<DATABASE>?sslmode=require
   ```

   The variable names above must match the placeholders used by the project's `application.properties`. If your local configuration uses different names, align the environment variables with that configuration.

3. Set any additional secrets required by the application, such as the JWT signing secret, AI provider key, or payment webhook secret. Use the exact property names referenced by the source code and configuration. Never commit real secrets.

4. Start the backend:

   ```bash
   mvn spring-boot:run
   ```

   Or build and run the JAR:

   ```bash
   mvn clean package
   java -jar target/*.jar
   ```

5. The backend commonly runs on `http://localhost:8080` unless the configured server port overrides it.

## Frontend Setup

Open a second terminal:

```bash
cd tomato-live-frontend
npm install
npm run dev
```

Vite normally serves the frontend at `http://localhost:5173`. Configure the frontend API base URL to point to the backend. For a deployed frontend, use the deployed backend URL and ensure the backend CORS configuration allows the frontend origin.

## Deployment

The current deployment plan is:

- **Backend:** Render Web Service (Docker).
- **Database:** Neon PostgreSQL.
- **Frontend:** Deploy separately (for example, using Vercel) when the frontend is ready.

For Render, configure the database and application secrets under the service's Environment settings. Typical database variables used by this project are:

```text
DB_URL
DB_USERNAME
DB_PASSWORD
```

Use a JDBC URL for `DB_URL`, not the raw `postgresql://` URL. Keep credentials private. Configure the application to bind to Render's injected `PORT` value, with a local fallback, where applicable.

A successful deployment should be verified by checking application logs and testing an API endpoint such as:

```text
GET /api/restaurants
```

A deployment marked "Live" does not by itself prove that database connectivity or every API is working.

## API Overview

The backend exposes REST APIs for the application's main domains. The following are examples of known route patterns; inspect the controllers for the complete and current request/response contracts.

| Domain | Example route |
|---|---|
| Restaurants | `GET /api/restaurants` |
| Food items by restaurant | `GET /api/food-items/restaurant/{restaurantId}` |
| Food item availability | `PATCH /api/food-items/{id}/availability?available={true/false}` |
| Rider location | WebSocket endpoint configured at `/ws` |
| Rider location messages | Application destination `/app/location` |
| Order location updates | Topic pattern `/topic/orders/{orderId}/location` |

Authentication requirements and HTTP methods may vary by endpoint. Refer to the corresponding controller and security configuration before integrating a client.

## Real-Time Tracking

The backend uses WebSocket messaging for rider location updates. The configured messaging pattern uses:

- WebSocket handshake endpoint: `/ws`
- Application destination prefix: `/app`
- Broker destination prefix: `/topic`
- Rider location message mapping: `/app/location`
- Order-specific location topic: `/topic/orders/{orderId}/location`

The frontend or another WebSocket client should subscribe to the relevant order topic and publish location updates according to the message structure expected by the WebSocket controller.

## Security Notes

- Do not commit `.env`, database passwords, JWT secrets, AI API keys, or payment secrets.
- Use HTTPS/WSS in deployed environments.
- Restrict CORS to trusted frontend origins in production.
- Protect customer, restaurant, rider, and administrative operations with the intended role checks.
- Verify payment webhook signatures before processing events.
- Use rotated credentials if a secret has been exposed.

## Testing Checklist

Before treating a deployment as production-ready, verify:

- [ ] Application starts successfully on the hosting platform.
- [ ] Database connection succeeds and schema is available.
- [ ] `GET /api/restaurants` returns the expected response.
- [ ] Authentication and role restrictions behave correctly.
- [ ] Order creation and status transitions work.
- [ ] Rider offers are created, accepted, and expired as expected.
- [ ] Expired offers allow dispatch to continue to another eligible rider.
- [ ] WebSocket location updates reach the correct order topic.
- [ ] Valid, invalid, and duplicate payment webhook events are handled correctly.
- [ ] Frontend can call the deployed backend without CORS errors.
- [ ] Load and concurrency tests have been run before making scale claims.

## Scalability

Tomato Live is intended to evolve toward handling high traffic and large order volumes. Reaching a target such as 50,000 users requires measurement and additional production engineering, including load testing, database indexing and connection-pool tuning, caching where appropriate, background job reliability, observability, and horizontal scaling. Do not interpret the target as a verified concurrent-user capacity unless supported by test results.

## Contributing

1. Create a feature branch.
2. Make focused changes and add/update tests.
3. Run backend and frontend checks.
4. Keep secrets and generated files out of commits.
5. Open a pull request with a clear summary and testing notes.

## License

Add the license selected for this project before distributing it publicly.
