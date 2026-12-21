# Architecture

```mermaid
flowchart LR
    Browser["Browser: HTML, CSS, vanilla JS<br/>sessionStorage JWT + MediaRecorder"]
    Spring["Spring Boot 3 / Java 21<br/>Controller → Service → Repository"]
    DB[("MySQL 8<br/>3NF + ciphertext")]
    ML["FastAPI / Python 3.11<br/>127.0.0.1:8000<br/>MiniLM + faster-whisper"]
    Disk[("Local audio storage<br/>AES-GCM .enc files")]
    Browser -->|"same-origin fetch :8080"| Spring
    Spring -->|"JdbcTemplate / SQL"| DB
    Spring -->|"HTTP timeouts / internal only"| ML
    Spring --> Disk
```

Spring serves frontend assets packaged by Maven. Only Spring is exposed to the browser.
Both services bind to loopback by default. Passwords use BCrypt, tokens expire after
30 minutes, and transcripts/audio paths/audio bytes use independent AES-GCM IVs.
Raw audio exists in memory only during upload and inference. Model weights run locally.
`/health` is a liveness check; it does not assert database or model readiness.
