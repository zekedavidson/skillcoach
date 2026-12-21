-- MySQL >= 8.0.16. Run against an empty skillcoach database.
SET NAMES utf8mb4;
SET time_zone = '+00:00';

CREATE TABLE users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(80) NOT NULL,
  email VARCHAR(254) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB;

CREATE TABLE subjects (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(80) NOT NULL UNIQUE,
  description VARCHAR(300) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE topics (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  subject_id BIGINT NOT NULL,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(500) NOT NULL,
  UNIQUE KEY uq_topic_subject_name (subject_id, name),
  FOREIGN KEY (subject_id) REFERENCES subjects(id)
) ENGINE=InnoDB;

CREATE TABLE topic_prerequisites (
  prereq_topic_id BIGINT NOT NULL,
  topic_id BIGINT NOT NULL,
  PRIMARY KEY (prereq_topic_id, topic_id),
  KEY idx_prerequisite_target (topic_id),
  CHECK (prereq_topic_id <> topic_id),
  FOREIGN KEY (prereq_topic_id) REFERENCES topics(id),
  FOREIGN KEY (topic_id) REFERENCES topics(id)
) ENGINE=InnoDB;

CREATE TABLE questions (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  topic_id BIGINT NOT NULL,
  prompt TEXT NOT NULL,
  reference_answer TEXT NOT NULL,
  difficulty VARCHAR(20) NOT NULL DEFAULT 'beginner',
  CHECK (difficulty IN ('beginner', 'intermediate', 'advanced')),
  FOREIGN KEY (topic_id) REFERENCES topics(id)
) ENGINE=InnoDB;

CREATE TABLE question_keywords (
  question_id BIGINT NOT NULL,
  keyword VARCHAR(100) NOT NULL,
  PRIMARY KEY (question_id, keyword),
  FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE attempts (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  question_id BIGINT NOT NULL,
  transcript_cipher MEDIUMBLOB NOT NULL,
  transcript_iv VARBINARY(12) NOT NULL,
  audio_path_cipher VARBINARY(2048),
  audio_path_iv VARBINARY(12),
  source VARCHAR(10) NOT NULL,
  duration_sec DOUBLE,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CHECK (OCTET_LENGTH(transcript_iv) = 12),
  CHECK ((audio_path_cipher IS NULL AND audio_path_iv IS NULL) OR
         (audio_path_cipher IS NOT NULL AND OCTET_LENGTH(audio_path_iv) = 12)),
  CHECK (source IN ('typed', 'audio')),
  CHECK (duration_sec IS NULL OR duration_sec > 0),
  KEY idx_attempt_user_created (user_id, created_at),
  KEY idx_attempt_question (question_id),
  FOREIGN KEY (user_id) REFERENCES users(id),
  FOREIGN KEY (question_id) REFERENCES questions(id)
) ENGINE=InnoDB;

CREATE TABLE attempt_scores (
  attempt_id BIGINT PRIMARY KEY,
  accuracy DECIMAL(4,2) NOT NULL,
  clarity DECIMAL(4,2) NOT NULL,
  missing_keywords JSON NOT NULL,
  feedback TEXT NOT NULL,
  CHECK (accuracy BETWEEN 0 AND 10),
  CHECK (clarity BETWEEN 0 AND 10),
  FOREIGN KEY (attempt_id) REFERENCES attempts(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- A deliberate materialized summary, recomputed from the most recent three attempts.
CREATE TABLE user_topic_mastery (
  user_id BIGINT NOT NULL,
  topic_id BIGINT NOT NULL,
  mastery DECIMAL(6,4) NOT NULL,
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (user_id, topic_id),
  KEY idx_mastery_topic (topic_id),
  CHECK (mastery BETWEEN 0 AND 10),
  FOREIGN KEY (user_id) REFERENCES users(id),
  FOREIGN KEY (topic_id) REFERENCES topics(id)
) ENGINE=InnoDB;
