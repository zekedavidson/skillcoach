# SkillCoach

A local adaptive technical-interview coach for CS/MCA students. Practice Java, DSA,
SQL and ML by typing or speaking, receive two 0–10 scores, and follow a study path
through the prerequisites behind your weak topics. All inference runs on your CPU.

## Prerequisites (Windows 11 / PowerShell)

- Java **21**, Maven **3.9+**, MySQL **8.0.16+**, Python **3.11** and a modern browser.
- Internet for the first dependency/model download, and several GB of free space for
  Python packages and model weights. Later runs can use cached models offline.
- Windows PowerShell 5.1 or PowerShell 7. The examples are run from the repository root.

Optional installs with WinGet (reopen PowerShell afterward):

```powershell
winget install --id EclipseAdoptium.Temurin.21.JDK --exact
winget install --id Apache.Maven --exact
winget install --id Python.Python.3.11 --exact
winget install --id Oracle.MySQL --exact --version 8.0.41
java -version
mvn -version
py -3.11 --version
mysql --version
```

If a package/version is unavailable in your WinGet catalog, use its official installer.
The authored versions are pinned in `backend/pom.xml` and the Python requirements.
PyTorch, Transformers, PyAV and CTranslate2 are dependencies of the required local
embedding/transcription libraries; no additional application framework is used.

## Set up

```powershell
.\scripts\setup.ps1
notepad .env
```

Setup creates `ml-service/.venv`, installs dependencies, copies `.env.example` if
necessary and generates independent random 32-byte base64 JWT/AES keys. Existing
`.env` files and keys are preserved. Set DB_URL, DB_USERNAME and DB_PASSWORD for your
MySQL instance. Treat `.env` and your encryption keys as private. Keep AES_KEY stable
while data exists; changing it makes earlier encrypted records unreadable.

Start MySQL using your installation's service manager. Import into a fresh database:

```powershell
.\scripts\database.ps1 -UserName root
```

This creates `skillcoach` and loads `schema.sql`, `seed.sql`, `views.sql`. It prompts
for the administrator password. Do not rerun the schema on a populated database.
Create a scoped app user in the MySQL client (choose your own password):

```sql
CREATE USER 'skillcoach'@'127.0.0.1' IDENTIFIED BY 'choose-your-own-database-password';
GRANT SELECT, INSERT, UPDATE, DELETE ON skillcoach.* TO 'skillcoach'@'127.0.0.1';
```

Set the same password in `.env`. The database name must match DB_URL. Use a custom
client path or port with `-MySql 'C:\path\mysql.exe' -Port 3306` if needed.

## Run

```powershell
.\run.ps1
```

Open [SkillCoach](http://127.0.0.1:8080). Register, start a practice interview, type
or record, review feedback, then follow your study path. The script builds the jar,
starts both services hidden, writes logs under `storage/logs`, and stops both on Ctrl+C.
MySQL runs separately. Initial ML startup downloads `all-MiniLM-L6-v2` and Whisper
`base`; `/health` becomes ready after both models load. Microphone access works on
localhost; allow permission when your browser asks.

To run each service in its own PowerShell terminal:

```powershell
# Terminal 1, from the repository root
. .\scripts\env.ps1
Import-ProjectEnv
$env:HF_HOME = Join-Path $ProjectRoot '.model-cache'
Set-Location ml-service
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

```powershell
# Terminal 2, from the repository root
. .\scripts\env.ps1
Import-ProjectEnv
Set-ProjectTools
mvn -f backend/pom.xml package
java -jar backend/target/skillcoach-1.0.0.jar
```

```powershell
Invoke-RestMethod http://127.0.0.1:8080/health
Invoke-RestMethod http://127.0.0.1:8000/health
```

`/health` is intentionally public; all `/api/**` routes except register/login require
a JWT. Backend defaults to loopback too. `ML_SERVICE_URL` must remain loopback.
Set `HF_HUB_OFFLINE=1` for offline runs after the models have downloaded. Set HF_HOME
to an absolute path when running services from different working directories.

## Tests and evaluation

```powershell
mvn -f backend/pom.xml test
.\ml-service\.venv\Scripts\python.exe -m pytest ml-service/tests -q
.\ml-service\.venv\Scripts\python.exe evaluation/evaluate.py
```

The evaluation command reads the ten illustrative rows in `dataset_template.csv`
and the canonical SQL seed, loads MiniLM, and writes `results/results.md`, predictions,
learned logistic coefficients, and two PNG charts. Run from any directory with an
absolute script path; use `--dataset path.csv` for your ~60 graded answers. Read
`evaluation/rubric.md` before collecting ratings. Results are a demonstration, not
validated research. Add real audio/reference `.txt` pairs under `evaluation/audio`
for RQ3. With none supplied, WER is explicitly reported as not run. Logistic regression
learns pass/fail probabilities from the three features; coefficients are not mixture weights.

Live smoke test, with both services and MySQL running:

```powershell
# Built-in Windows speech synthesis creates an explicit synthetic fixture.
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\make-smoke-audio.ps1
.\ml-service\.venv\Scripts\python.exe scripts/smoke.py
# Or use your own spoken WAV:
.\ml-service\.venv\Scripts\python.exe scripts/smoke.py --audio C:\recordings\answer.wav
```

The smoke test creates two disposable accounts and three attempts. It covers register,
login, authenticated topics, a perfect typed answer, real Whisper transcription, a weak
Trees answer, prerequisite order, dashboard, and cross-user answer privacy. It leaves
its records for inspection. Synthetic speech only verifies the pipeline;
`storage/smoke/smoke.wav` and `smoke.txt` are kept separate from research recordings.

Index experiment:

```powershell
.\scripts\database.ps1 -UserName root -Explain
```

Output is captured in `evaluation/results/explain.txt`. See `database/normalization.md`
for measured and expected behavior. SQL analytics are in `database/analytics.sql`.

## API

Use `Authorization: Bearer <token>`. JSON errors are `{ "status": 400, "message": "…" }`.

| Method | Route | Input / purpose |
|---|---|---|
| POST | `/api/auth/register` | name, email, password (10+ characters, ≤72 UTF-8 bytes) |
| POST | `/api/auth/login` | email, password → token, name, userId, expiresIn |
| GET | `/api/subjects` | Four subjects |
| GET | `/api/topics?subjectId=1` | Optional subject filter |
| GET | `/api/questions?topicId=1` | Prompts only; reference answers stay internal |
| GET | `/api/questions/{id}` | One question prompt |
| GET | `/api/questions/next?subjectId=1` | Weakest eligible topic; recent questions avoided |
| POST | `/api/attempts` | questionId, answerText; optional positive durationSec |
| POST | `/api/attempts/audio` | Multipart questionId + audio; WebM/Ogg/WAV ≤10 MB |
| GET | `/api/attempts/{id}` | Owner's decrypted transcript, scores, feedback, root causes |
| GET | `/api/study-path?topicId=10` | Target + unmastered ancestors in topological order |
| GET | `/api/dashboard` | Summary, 30-day trend, weakest topics, subjects, averages, latest |
| POST/PUT/DELETE | `/api/subjects[/{id}]` | name, description |
| POST/PUT/DELETE | `/api/topics[/{id}]` | subjectId, name, description |
| POST/PUT/DELETE | `/api/questions[/{id}]` | topicId, prompt, referenceAnswer, difficulty, 4–6 keywords |
| POST | `/api/topic-prerequisites` | prereqTopicId, topicId; cycle creation rejected |

This local academic app has one authenticated role. All signed-in students can edit
the shared catalog through the CRUD API for demonstrations. A public deployment would
need curriculum edit authorization; the UI exposes student practice actions only.

Internal service: `POST /score` accepts snake_case question_id, answer_text,
reference_answer, keywords, optional duration_sec; returns accuracy, clarity,
missing_keywords, feedback and diagnostic sub_scores. `POST /transcribe` accepts raw
audio bytes with an audio Content-Type and returns text/duration_sec. Do not send
multipart directly to the ML service. Both services have `GET /health`.

## Implementation notes

Mastered means strictly above 7.5; 5 through 7.5 is learning; below 5 is weak. Untested
topics start at zero. Next-question selection requires every direct prerequisite to
be mastered and breaks equal scores by topic ID. If everything is mastered, the
lowest mastered eligible topic is offered for revision. Cross-subject prerequisites
still apply when filtering by subject. Two questions per topic are rotated against
the user's most recent ten attempts.

Scoring uses 0.4 keyword coverage, 0.2 TF-IDF cosine, 0.4 embedding cosine. Clarity
uses length, sentence length, fillers and optional speech pace. This is a transparent
practice heuristic; it cannot reliably verify every technical statement or negation.

ML calls finish before the short database transaction opens. A user row lock serializes
concurrent mastery updates. The transaction writes attempt, score and last-three
mastery together. Audio files contain 12 IV bytes followed by AES-GCM ciphertext/tag;
DB transcripts and audio paths store ciphertext and their separate IVs. Failed
transcription/scoring/database writes remove the encrypted file. A crash can leave
orphan ciphertext, which can be removed after checking DB references. Spring multipart
threshold is raised to keep the allowed raw upload in memory, avoiding plaintext temp files.

## Repository and syllabus

| Subject | Implementation |
|---|---|
| Core Java / software engineering | Java records, layered MVC, HttpClient, JUnit, Maven |
| ADBMS | 3NF schema, constraints, handwritten joins, window functions, EXPLAIN, transactions |
| Network security / cryptography | BCrypt strength 10, 30-minute HS256 JWT, AES-256-GCM |
| Graph theory / DSA | Adjacency lists, Kahn cycle detection, reverse BFS, topological study paths |
| Machine learning | Keyword/TF-IDF/MiniLM scoring; held-out logistic baseline comparison |
| Deep learning | Local Whisper base CPU/int8 speech transcription |
| Research methodology | Rubric, MAE, Pearson/Spearman, confusion matrices, WER, limitations |

`docs` contains architecture, ER, class and use-case Mermaid diagrams. Phase-by-phase
file lists, run commands and verification evidence are in `docs/phase-log.md`.

## Screenshots

Screenshots from the implemented interface are stored under `docs/screenshots`:

![Overview](docs/screenshots/overview-desktop.jpg)

[Desktop feedback](docs/screenshots/result-desktop.jpg) ·
[Mobile practice](docs/screenshots/practice-mobile.jpg) ·
[Mobile study path](docs/screenshots/path-mobile.jpg)

The login, overview, practice and study-path views can be reproduced at
`/#login`, `/#dashboard`, `/#interview`, and `/#path`. Account pages use real database
data; the frontend never fabricates progress. See the verification log for the precise
browser checks completed in this environment.

## Troubleshooting

Check `storage/logs` for startup failures. Missing JWT_SECRET/AES_KEY deliberately stops
Spring startup. MySQL must be running and schema/seed/views loaded. A model download
may take several minutes on first launch; wait for Uvicorn's startup-complete message.
If port 8000 is occupied, stop your old ML instance before relaunching. To keep another
application on 8080, use `.\run.ps1 -Port 8081` and pass `--base-url http://127.0.0.1:8081`
to the smoke test. An expired token returns to login. Keep the database,
audio directory and AES key together when backing up practice history.

Library references: [JJWT](https://github.com/jwtk/jjwt/blob/main/README.adoc),
[faster-whisper](https://github.com/SYSTRAN/faster-whisper/blob/master/README.md),
[MySQL CHECK constraints](https://dev.mysql.com/worklog/task/?id=929).
