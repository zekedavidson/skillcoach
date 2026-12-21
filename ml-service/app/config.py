"""Transparent academic scoring defaults; all components are scaled to [0, 1]."""
ACCURACY_WEIGHTS = (0.4, 0.2, 0.4)  # keywords, TF-IDF, embeddings
EMBEDDING_MODEL = "sentence-transformers/all-MiniLM-L6-v2"
WHISPER_MODEL = "base"
MAX_AUDIO_BYTES = 10 * 1024 * 1024
MAX_DURATION_SEC = 7200
