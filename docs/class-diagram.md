# Java layers

```mermaid
classDiagram
    CatalogController --> CatalogService
    CatalogService --> CatalogRepository
    AuthController --> AuthService
    AuthService --> UserRepository
    AuthService --> JwtService
    InterviewController --> InterviewService
    InterviewService --> MlClient
    InterviewService --> CryptoService
    InterviewService --> AttemptWriter
    AttemptWriter --> AttemptRepository
    AttemptWriter --> UserRepository
    InterviewService --> GraphService
    GraphService --> SkillGraph
    GraphService --> CatalogRepository
    GraphService --> AttemptRepository
    DashboardController --> DashboardService
    DashboardService --> DashboardRepository
    JwtFilter --> JwtService
    CatalogRepository --> JdbcTemplate
    AttemptRepository --> JdbcTemplate
    UserRepository --> JdbcTemplate
    DashboardRepository --> JdbcTemplate
```

Model entities and DTOs are Java records in `Models`. Controllers only translate HTTP;
services own rules/transactions; repository classes contain all handwritten SQL.
