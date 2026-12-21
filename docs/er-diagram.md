# Entity relationships

```mermaid
erDiagram
    users ||--o{ attempts : submits
    subjects ||--o{ topics : contains
    topics ||--o{ questions : has
    topics ||--o{ topic_prerequisites : prerequisite
    topics ||--o{ topic_prerequisites : target
    questions ||--o{ question_keywords : defines
    questions ||--o{ attempts : answered
    attempts ||--|| attempt_scores : receives
    users ||--o{ user_topic_mastery : tracks
    topics ||--o{ user_topic_mastery : measured
    users { bigint id PK
      varchar email UK
      varchar password_hash }
    topics { bigint id PK
      bigint subject_id FK
      varchar name }
    attempts { bigint id PK
      bigint user_id FK
      bigint question_id FK
      blob transcript_cipher
      binary transcript_iv
      binary audio_path_cipher
      binary audio_path_iv
      timestamp created_at }
    attempt_scores { bigint attempt_id PK,FK
      decimal accuracy
      decimal clarity
      json missing_keywords }
    user_topic_mastery { bigint user_id PK,FK
      bigint topic_id PK,FK
      decimal mastery }
```
