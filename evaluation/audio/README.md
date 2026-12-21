# Speech evaluation recordings

Add paired files such as `answer01.wav` and `answer01.txt`. Audio is ignored by git.
Text files should contain the actual spoken words, including mistakes. The evaluation
script transcribes every recording with English CPU/int8 Whisper base and computes
corpus WER using jiwer. With no recordings it explicitly reports RQ3 as not run.
