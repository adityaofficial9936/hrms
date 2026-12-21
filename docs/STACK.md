# **3. Complete production technology stack**

Use technologies that solve actual production problems rather than adding unnecessary complexity.

| Category                | Technology                                  |
| ----------------------- | ------------------------------------------- |
| Programming language    | Java 21 LTS                                 |
| Backend framework       | Spring Boot                                 |
| API development         | Spring MVC                                  |
| Security                | Spring Security                             |
| Authentication          | JWT, OAuth 2.0, OIDC                        |
| ORM                     | Hibernate                                   |
| Data access             | Spring Data JPA                             |
| Database                | PostgreSQL                                  |
| Database migrations     | Flyway                                      |
| Cache                   | Redis                                       |
| Connection pooling      | HikariCP                                    |
| Build tool              | Maven                                       |
| DTO mapping             | MapStruct                                   |
| Validation              | Jakarta Bean Validation                     |
| Scheduling              | Quartz Scheduler                            |
| Batch processing        | Spring Batch                                |
| Asynchronous processing | Transactional outbox + background workers   |
| Message broker          | RabbitMQ, when required                     |
| API documentation       | Springdoc OpenAPI                           |
| Frontend                | React.js + TypeScript                       |
| Build tool              | Vite                                        |
| Styling                 | Tailwind CSS                                |
| UI components           | shadcn/ui                                   |
| Server state            | TanStack Query                              |
| Client state            | Redux Toolkit                               |
| Forms                   | React Hook Form + Zod                       |
| Tables                  | TanStack Table                              |
| Charts                  | Recharts                                    |
| Calendar                | FullCalendar                                |
| File storage            | AWS S3 or compatible private object storage |
| Email                   | Resend or AWS SES                           |
| PDF generation          | Apache PDFBox                               |
| Excel generation        | Apache POI                                  |
| Payment integration     | Razorpay                                    |
| Unit testing            | JUnit 5 + Mockito                           |
| Integration testing     | Testcontainers                              |
| Frontend testing        | Vitest + React Testing Library              |
| End-to-end testing      | Playwright                                  |
| Load testing            | k6                                          |
| Containerization        | Docker + Docker Compose                     |
| CI/CD                   | GitHub Actions                              |
| Monitoring              | Prometheus + Grafana                        |
| Application metrics     | Spring Boot Actuator + Micrometer           |
| Distributed tracing     | OpenTelemetry                               |
| Error tracking          | Sentry                                      |
| DNS and edge security   | Cloudflare                                  |
| Version control         | Git + GitHub                                |

Codex should select mutually compatible, supported dependency versions and pin them in the project configuration rather than blindly installing the latest versions.
