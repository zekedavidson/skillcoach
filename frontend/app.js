"use strict";

const $ = (selector, root = document) => root.querySelector(selector);
const escapeHtml = (value) =>
  String(value ?? "").replace(
    /[&<>"']/g,
    (c) =>
      ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[
        c
      ],
  );
const number = (value) => Number(value || 0);
const decimal = (value) => number(value).toFixed(1);
const arrow = '<span aria-hidden="true">→</span>';
const main = $("#main");
let registering = false;
let currentQuestion = null;
let selectedSubject = "";
let timerId = null;
let startedAt = 0;
let recorder = null;
let stream = null;
let audioBlob = null;
let audioUrl = null;
let submitting = false;
let version = 0;

async function api(path, options = {}) {
  const headers = new Headers(options.headers || {});
  const token = sessionStorage.getItem("token");
  if (token) headers.set("Authorization", `Bearer ${token}`);
  if (options.body && !(options.body instanceof FormData))
    headers.set("Content-Type", "application/json");
  let response;
  try {
    response = await fetch(`/api${path}`, { ...options, headers });
  } catch {
    throw new Error(
      "Cannot reach SkillCoach. Check that the backend is running and try again.",
    );
  }
  if (response.status === 401 && !path.startsWith("/auth/")) {
    sessionStorage.clear();
    location.hash = "login";
    throw new Error("Your session expired. Please log in again.");
  }
  const text = await response.text();
  let data;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    throw new Error(
      "The server returned an unexpected response. Please try again.",
    );
  }
  if (!response.ok)
    throw new Error(
      data?.message ||
        `The request failed (${response.status}). Please try again.`,
    );
  return data;
}

function announce(text) {
  $("#announcement").textContent = text;
}
function showError(error, target = "#form-error") {
  let element = $(target);
  if (!element) {
    element = document.createElement("p");
    element.className = "error-message";
    element.setAttribute("role", "alert");
    main.prepend(element);
  }
  element.textContent = error.message;
  element.hidden = false;
}
function statusBadge(mastery, attempted = true) {
  const value = number(mastery);
  if (!attempted) return '<span class="badge neutral">Not practiced</span>';
  const status = value > 7.5 ? "mastered" : value >= 5 ? "learning" : "weak";
  const labels = {
    mastered: "Mastered",
    learning: "Learning",
    weak: "Needs practice",
  };
  return `<span class="badge ${status}">${labels[status]}</span>`;
}
function prettyDate(value) {
  const text = String(value);
  return new Date(
    /^\d{4}-\d{2}-\d{2}$/.test(text) ? `${text}T12:00:00` : text,
  ).toLocaleDateString(undefined, { month: "short", day: "numeric" });
}
function minutes(seconds) {
  return `${String(Math.floor(seconds / 60)).padStart(2, "0")}:${String(seconds % 60).padStart(2, "0")}`;
}
function cleanupRecording() {
  if (recorder && recorder.state !== "inactive") {
    recorder.onstop = null;
    recorder.stop();
  }
  stream?.getTracks().forEach((track) => track.stop());
  stream = null;
  recorder = null;
  if (audioUrl) URL.revokeObjectURL(audioUrl);
  audioUrl = null;
  audioBlob = null;
  clearInterval(timerId);
  timerId = null;
}

function authMode(isRegister) {
  registering = isRegister;
  $("#auth-heading").textContent = isRegister
    ? "Make room for growth."
    : "Welcome back.";
  $("#auth-description").textContent = isRegister
    ? "Create your personal practice space."
    : "Pick up where you left off.";
  $("#auth-submit").innerHTML =
    `${isRegister ? "Create account" : "Log in"} ${arrow}`;
  $("#name-field").hidden = !isRegister;
  $("#name").required = isRegister;
  $("#password").autocomplete = isRegister
    ? "new-password"
    : "current-password";
  $("#password").minLength = isRegister ? 10 : 1;
  $("#password-hint").hidden = !isRegister;
  $("#auth-error").hidden = true;
  document.querySelectorAll(".auth-tabs button").forEach((button) => {
    const active = (button.dataset.action === "auth-register") === isRegister;
    button.classList.toggle("active", active);
    button.setAttribute("aria-pressed", String(active));
  });
}

$("#auth-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const button = $("#auth-submit");
  button.disabled = true;
  $("#auth-error").hidden = true;
  try {
    const body = {
      email: $("#email").value.trim(),
      password: $("#password").value,
    };
    if (registering) body.name = $("#name").value.trim();
    const data = await api(`/auth/${registering ? "register" : "login"}`, {
      method: "POST",
      body: JSON.stringify(body),
    });
    sessionStorage.setItem("token", data.token);
    sessionStorage.setItem("name", data.name);
    $("#password").value = "";
    location.hash = "dashboard";
  } catch (error) {
    showError(error, "#auth-error");
  } finally {
    button.disabled = false;
  }
});

function trendChart(points) {
  if (!points.length)
    return '<div class="empty-chart"><strong>Your progress will take shape here.</strong><span>Complete your first interview to start your score trend.</span></div>';
  const left = 32,
    right = 540,
    top = 12,
    bottom = 168;
  const x = (i) =>
    points.length === 1
      ? (left + right) / 2
      : left + (i * (right - left)) / (points.length - 1);
  const y = (score) => bottom - (number(score) / 10) * (bottom - top);
  const coordinates = points
    .map((point, i) => `${x(i)},${y(point.score)}`)
    .join(" ");
  const ticks = [0, 2.5, 5, 7.5, 10]
    .map(
      (tick) =>
        `<line class="grid" x1="${left}" y1="${y(tick)}" x2="${right}" y2="${y(tick)}"/><text x="20" y="${y(tick) + 3}" text-anchor="end">${tick}</text>`,
    )
    .join("");
  const labels = points.filter(
    (_, i) =>
      i === 0 ||
      i === points.length - 1 ||
      (points.length > 6 && i === Math.floor(points.length / 2)),
  );
  return `<svg class="chart" viewBox="0 0 558 202" role="img" aria-label="Average overall score per day, out of ten">${ticks}<polyline class="trend-line" points="${coordinates}"/>${points.map((point, i) => `<circle class="trend-point" cx="${x(i)}" cy="${y(point.score)}" r="4"><title>${escapeHtml(prettyDate(point.day))}: ${decimal(point.score)} out of 10</title></circle>`).join("")}${labels.map((point) => `<text x="${x(points.indexOf(point))}" y="195" text-anchor="middle">${escapeHtml(prettyDate(point.day))}</text>`).join("")}</svg><details class="field-hint"><summary>View chart data</summary>${points.map((point) => `${escapeHtml(prettyDate(point.day))}: ${decimal(point.score)}/10`).join("<br>")}</details>`;
}

async function dashboard(v) {
  const data = await api("/dashboard");
  if (v !== version) return;
  const s = data.summary;
  const name = (sessionStorage.getItem("name") || "there").split(" ")[0];
  const totalAttempts = number(s.attempts);
  const maxSubject = Math.max(
    1,
    ...data.subjects.map((subject) => number(subject.attempts)),
  );
  main.innerHTML = `
    <div class="page-heading"><div><p class="greeting">Good to see you, ${escapeHtml(name)}.</p><h1>Keep your learning moving.</h1><p>A little practice today. A stronger foundation for tomorrow.</p></div><a class="button primary" href="#interview">Start practicing ${arrow}</a></div>
    <section class="practice-banner" aria-labelledby="next-heading"><div><h2 id="next-heading">Your next step, picked for you.</h2><p>Practice the concepts that will make the biggest difference.</p><div class="banner-detail"><span>4 subjects</span><span class="dot"></span><span>${number(s.total_topics)} connected topics</span><span class="dot"></span><span>Your own pace</span></div></div><a href="#path" class="button inverse">Explore my study path ${arrow}</a></section>
    <div class="stats-row" aria-label="Your practice statistics"><div class="stat"><div class="stat-label">Practice attempts</div><div class="stat-number">${totalAttempts}</div><div class="stat-note">Every explanation is a step forward</div></div><div class="stat"><div class="stat-label">Average score</div><div class="stat-number">${totalAttempts ? decimal(s.average_score) : "—"} <small>/ 10</small></div><div class="stat-note">70% accuracy · 30% clarity</div></div><div class="stat"><div class="stat-label">Topics explored</div><div class="stat-number">${number(s.practiced_topics)} <small>/ ${number(s.total_topics)}</small></div><div class="stat-note">Build across your core subjects</div></div><div class="stat"><div class="stat-label">Topics mastered</div><div class="stat-number">${number(s.mastered_topics)}</div><div class="stat-note">Rolling mastery above 7.5</div></div></div>
    <div class="dashboard-charts"><section class="panel"><div class="section-heading"><div><h2>Your progress, over time</h2><p>Daily average · past 30 days</p></div><div class="chart-legend"><span><i></i>Overall score</span></div></div>${trendChart(data.trend)}</section><section class="panel"><div class="section-heading"><div><h2>A little of everything</h2><p>Practice attempts by subject</p></div></div>${data.subjects.map((subject) => `<div class="subject-row"><div><span>${escapeHtml(subject.name === "ML" ? "Machine learning" : subject.name)}</span><span>${number(subject.attempts)} attempt${number(subject.attempts) === 1 ? "" : "s"}</span></div><div class="bar-track" role="img" aria-label="${escapeHtml(subject.name)}: ${number(subject.attempts)} attempts"><div class="bar-fill" data-width="${(number(subject.attempts) / maxSubject) * 100}"></div></div></div>`).join("")}</section></div>
    <div class="dashboard-lower"><section class="panel"><div class="section-heading"><div><h2>Give these a little attention</h2><p>Your lowest rolling mastery scores</p></div><a href="#path">Study path ${arrow}</a></div>${data.weakestTopics.length ? data.weakestTopics.map((topic, i) => `<div class="topic-row"><span class="topic-index">${String(i + 1).padStart(2, "0")}</span><div class="row-detail"><strong>${escapeHtml(topic.name)}</strong><small>${escapeHtml(topic.subject)} · ${decimal(topic.mastery)} / 10</small></div><a href="#path/${number(topic.id)}">${statusBadge(topic.mastery)}<span aria-hidden="true">↗</span></a></div>`).join("") : '<p class="empty-copy">Your first answer will help us find where to focus. Start with a short practice interview.</p>'}<p class="panel-footer">Mastery is the average of your last three scores in a topic.</p></section><section class="panel"><div class="section-heading"><div><h2>Recent practice</h2><p>Your latest attempt in each topic</p></div></div>${data.latestAttempts.length ? `<div class="table-wrap"><table><thead><tr><th scope="col">Topic</th><th scope="col">Score</th><th scope="col">Date</th></tr></thead><tbody>${data.latestAttempts.map((a) => `<tr><td><a href="#result/${number(a.id)}">${escapeHtml(a.topic)}</a><div class="field-hint">${escapeHtml(a.subject)}</div></td><td class="score-cell">${decimal(a.overall)} <span class="muted">/ 10</span></td><td class="muted">${escapeHtml(prettyDate(a.created_at))}</td></tr>`).join("")}</tbody></table></div>` : '<p class="empty-copy">A fresh start. Your completed interviews will appear here, ready to revisit.</p>'}</section></div>`;
  applyBars();
}

function applyBars() {
  main.querySelectorAll("[data-width]").forEach((element) => {
    element.style.width = `${Math.max(0, Math.min(100, number(element.dataset.width)))}%`;
  });
}

async function interview(v) {
  const [subjects, question] = await Promise.all([
    api("/subjects"),
    api(
      `/questions/next${selectedSubject ? `?subjectId=${encodeURIComponent(selectedSubject)}` : ""}`,
    ),
  ]);
  const path = await api(`/study-path?topicId=${question.topicId}`);
  if (v !== version) return;
  currentQuestion = question;
  startedAt = Date.now();
  main.innerHTML = `<div class="page-heading"><div><h1>Let’s work through it.</h1><p>Think it through. Explain it your way. Learn from the feedback.</p></div><span class="timer" id="timer" aria-label="Elapsed practice time">00:00</span></div>
    <div class="practice-controls"><label for="subject-choice">Choose your focus<select id="subject-choice"><option value="">All subjects · adaptive</option>${subjects.map((s) => `<option value="${s.id}" ${String(s.id) === selectedSubject ? "selected" : ""}>${escapeHtml(s.name)}</option>`).join("")}</select></label><button class="button" data-action="new-question">Another question ${arrow}</button></div>
    <div class="interview-grid"><div><section class="panel question-panel"><div class="question-meta"><span class="badge neutral">${escapeHtml(question.subjectName)}</span><span class="badge neutral">${escapeHtml(question.difficulty)}</span></div><h2 class="question-text">${escapeHtml(question.prompt)}</h2><p class="question-help">${escapeHtml(question.topicName)} · Explain the idea, how it works, and an example.</p></section>
    <section class="panel answer-panel"><div class="answer-heading"><h2>Your explanation</h2><div class="segmented" role="group" aria-label="Answer method"><button data-action="mode-type" aria-pressed="true">Type answer</button><button data-action="mode-record" aria-pressed="false">Record voice</button></div></div><div id="typed-area"><label class="sr-only" for="answer-text">Your typed answer</label><textarea id="answer-text" maxlength="12000" placeholder="Start with what you know. Define the concept, then walk through how it works…"></textarea><div class="answer-foot"><span>Aim for a clear explanation in your own words.</span><span id="word-count">0 words</span></div></div><div id="voice-area" hidden><div class="recorder"><button class="record-button" data-action="record" aria-label="Start recording" aria-pressed="false"><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="8" y="2" width="8" height="13" rx="4"/><path d="M5 10v2a7 7 0 0 0 14 0v-2m-7 9v3m-4 0h8"/></svg></button><strong id="record-status">Ready when you are.</strong><p>Press the microphone to start. Press again to stop.</p><p class="record-note">Your browser will ask for microphone access. Up to 10 MB per answer.</p><audio id="audio-preview" controls hidden></audio><button class="text-button" id="record-again" data-action="record-again" hidden>Discard and record again</button></div></div><p id="form-error" class="error-message" role="alert" hidden></p><div class="submit-row"><p id="submit-status" role="status">There’s no rush. A thoughtful answer is a good answer.</p><button id="submit-answer" class="button primary" data-action="submit-answer">Get my feedback ${arrow}</button></div></section></div>
    <aside class="panel context-panel"><h2>What we’re listening for</h2><p>Two parts of a strong explanation.</p><ul><li><strong>Accuracy:</strong> the right concepts and connections.</li><li><strong>Clarity:</strong> a complete, easy-to-follow explanation.</li></ul><hr class="context-divider"><h2>The foundation behind this</h2><p>A little context for where this topic fits.</p><ol class="mini-path">${path.steps.map((step) => `<li>${escapeHtml(step.name)}</li>`).join("")}</ol><a class="text-button" href="#path/${question.topicId}">Explore this study path ${arrow}</a><hr class="context-divider"><p class="overall-note">Feedback is a guide for practice. Check technical details against your course material.</p></aside></div>`;
  timerId = setInterval(() => {
    const timer = $("#timer");
    if (timer)
      timer.textContent = minutes(Math.floor((Date.now() - startedAt) / 1000));
  }, 1000);
  $("#answer-text").addEventListener("input", (event) => {
    $("#word-count").textContent =
      `${event.target.value.trim().split(/\s+/).filter(Boolean).length} words`;
  });
  $("#subject-choice").addEventListener("change", (event) => {
    selectedSubject = event.target.value;
    refreshInterview();
  });
}

function refreshInterview() {
  cleanupRecording();
  route();
}
function mode(record) {
  if (submitting) return;
  if (!record && recorder?.state === "recording") recorder.stop();
  $("#typed-area").hidden = record;
  $("#voice-area").hidden = !record;
  $('[data-action="mode-type"]').setAttribute("aria-pressed", String(!record));
  $('[data-action="mode-record"]').setAttribute("aria-pressed", String(record));
}

async function record() {
  if (submitting) return;
  if (recorder?.state === "recording") {
    recorder.stop();
    return;
  }
  if (!navigator.mediaDevices?.getUserMedia || !window.MediaRecorder)
    throw new Error(
      "Voice recording is unavailable in this browser. Use a current Edge, Chrome or Firefox on localhost, or type your answer.",
    );
  try {
    stream = await navigator.mediaDevices.getUserMedia({ audio: true });
  } catch {
    throw new Error(
      "Microphone access was not granted. Allow it in browser permissions or choose Type answer.",
    );
  }
  if (!$("#voice-area") || $("#voice-area").hidden) {
    stream.getTracks().forEach((t) => t.stop());
    return;
  }
  const mime = [
    "audio/webm;codecs=opus",
    "audio/webm",
    "audio/ogg;codecs=opus",
  ].find((type) => MediaRecorder.isTypeSupported(type));
  if (!mime) {
    stream.getTracks().forEach((t) => t.stop());
    throw new Error(
      "This browser cannot record WebM or Ogg audio. Try Edge, Chrome or Firefox.",
    );
  }
  if (audioUrl) URL.revokeObjectURL(audioUrl);
  audioBlob = null;
  const chunks = [];
  let bytes = 0;
  recorder = new MediaRecorder(stream, { mimeType: mime });
  recorder.ondataavailable = (event) => {
    if (event.data.size) {
      chunks.push(event.data);
      bytes += event.data.size;
    }
    if (bytes >= 9.5 * 1024 * 1024 && recorder.state === "recording")
      recorder.stop();
  };
  recorder.onstop = () => {
    stream?.getTracks().forEach((t) => t.stop());
    audioBlob = new Blob(chunks, { type: mime });
    audioUrl = URL.createObjectURL(audioBlob);
    const preview = $("#audio-preview");
    if (!preview) return;
    preview.src = audioUrl;
    preview.hidden = false;
    $("#record-again").hidden = false;
    $("#record-status").textContent = "Your recording is ready.";
    const button = $('[data-action="record"]');
    button.classList.remove("recording");
    button.setAttribute("aria-pressed", "false");
    button.setAttribute("aria-label", "Record another answer");
    announce("Recording stopped. Preview your answer or get feedback.");
  };
  recorder.onerror = () => {
    stream?.getTracks().forEach((t) => t.stop());
    showError(new Error("Recording failed. Try again or type your answer."));
  };
  recorder.start(500);
  $("#audio-preview").hidden = true;
  $("#record-again").hidden = true;
  $("#record-status").textContent = "Recording… take your time.";
  const button = $('[data-action="record"]');
  button.classList.add("recording");
  button.setAttribute("aria-pressed", "true");
  button.setAttribute("aria-label", "Stop recording");
  announce("Recording started. Press the microphone again to stop.");
}

async function submitAnswer() {
  if (submitting) return;
  const voice = !$("#voice-area").hidden;
  if (recorder?.state === "recording")
    throw new Error("Stop the recording before requesting feedback.");
  const answer = $("#answer-text").value.trim();
  if (voice && (!audioBlob || audioBlob.size === 0))
    throw new Error("Record your answer first, or choose Type answer.");
  if (!voice && !answer) {
    $("#answer-text").focus();
    throw new Error("Write an explanation before requesting feedback.");
  }
  submitting = true;
  $("#form-error").hidden = true;
  const button = $("#submit-answer");
  button.disabled = true;
  button.textContent = voice
    ? "Transcribing & scoring…"
    : "Reading your answer…";
  $("#submit-status").textContent = voice
    ? "Speech can take a minute on CPU. Keep this page open."
    : "Looking at accuracy, clarity and the foundations behind your answer.";
  try {
    let data;
    if (voice) {
      const form = new FormData();
      form.append("questionId", currentQuestion.id);
      form.append(
        "audio",
        audioBlob,
        audioBlob.type.includes("ogg") ? "answer.ogg" : "answer.webm",
      );
      data = await api("/attempts/audio", { method: "POST", body: form });
    } else
      data = await api("/attempts", {
        method: "POST",
        body: JSON.stringify({
          questionId: currentQuestion.id,
          answerText: answer,
        }),
      });
    sessionStorage.setItem("lastTopic", String(data.question.topicId));
    location.hash = `result/${data.id}`;
  } finally {
    submitting = false;
    if (button.isConnected) {
      button.disabled = false;
      button.innerHTML = `Get my feedback ${arrow}`;
    }
  }
}

async function result(id, v) {
  if (!/^\d+$/.test(id || ""))
    throw new Error("Choose a completed attempt from your overview.");
  const data = await api(`/attempts/${id}`);
  if (v !== version) return;
  const q = data.question,
    s = data.scores;
  sessionStorage.setItem("lastTopic", String(q.topicId));
  main.innerHTML = `<div class="page-heading"><div><h1>Every answer teaches you something.</h1><p>Your feedback on ${escapeHtml(q.topicName)}.</p></div><a href="#interview" class="button primary">Keep practicing ${arrow}</a></div><div class="result-grid"><div><section class="panel"><div class="section-heading"><div><h2>Your explanation, reviewed</h2><p>${escapeHtml(q.subjectName)} · ${escapeHtml(prettyDate(data.createdAt))} · ${data.source === "audio" ? "Voice answer" : "Typed answer"}</p></div><span class="badge neutral">${decimal(data.overall)} / 10 overall</span></div><div class="score-pair"><div><span>Technical accuracy</span><strong>${decimal(s.accuracy)} <small>/ 10</small></strong><div class="bar-track"><div class="bar-fill" data-width="${number(s.accuracy) * 10}"></div></div></div><div><span>Clarity of explanation</span><strong>${decimal(s.clarity)} <small>/ 10</small></strong><div class="bar-track"><div class="bar-fill" data-width="${number(s.clarity) * 10}"></div></div></div></div><p class="overall-note">Overall = 70% accuracy + 30% clarity.</p><hr class="context-divider"><h2>What to take into your next answer</h2><p class="feedback-text">${escapeHtml(s.feedback)}</p><h3>Concepts to revisit</h3><div class="keyword-list">${s.missingKeywords.length ? s.missingKeywords.map((word) => `<span class="badge weak">${escapeHtml(word)}</span>`).join("") : '<span class="badge mastered">All reference keywords covered</span>'}</div></section><section class="panel"><h2>The question</h2><p class="feedback-text">${escapeHtml(q.prompt)}</p><h3>${data.source === "audio" ? "Your transcript" : "Your answer"}</h3><p class="transcript">${escapeHtml(data.transcript)}</p></section></div><aside class="panel context-panel"><h2>Build from the foundation</h2><p>${data.rootCauses.length ? "These prerequisite topics are ready to practice and could explain the gap." : "Explore the concepts behind this question and see your next steps."}</p>${data.rootCauses.map((step) => `<div class="topic-row"><div class="row-detail"><strong><a href="#path/${step.id}">${escapeHtml(step.name)}</a></strong><small>${escapeHtml(step.subjectName)} · ${decimal(step.mastery)} / 10</small></div></div>`).join("")}<a class="button full" href="#path/${q.topicId}">See my study path ${arrow}</a><hr class="context-divider"><p>One answer is a snapshot. Your topic mastery uses your last three attempts.</p></aside></div>`;
  applyBars();
}

async function studyPath(id, v) {
  const [topics, subjects, dashboardData] = await Promise.all([
    api("/topics"),
    api("/subjects"),
    api("/dashboard"),
  ]);
  const topicId = /^\d+$/.test(id || "")
    ? Number(id)
    : Number(sessionStorage.getItem("lastTopic") || topics[0]?.id);
  if (!topicId) throw new Error("There are no topics in the curriculum yet.");
  const data = await api(`/study-path?topicId=${topicId}`);
  if (v !== version) return;
  const selected = topics.find((t) => t.id === topicId);
  const attempted = new Map(
    dashboardData.topics.map((t) => [t.id, number(t.attempts)]),
  );
  main.innerHTML = `<div class="page-heading"><div><h1>Strong roots. Steady progress.</h1><p>A path through the concepts behind ${escapeHtml(selected?.name)}.</p></div><div class="path-selector"><label for="topic-choice">Build toward</label><select id="topic-choice" class="full">${subjects
    .map(
      (s) =>
        `<optgroup label="${escapeHtml(s.name)}">${topics
          .filter((t) => t.subjectId === s.id)
          .map(
            (t) =>
              `<option value="${t.id}" ${t.id === topicId ? "selected" : ""}>${escapeHtml(t.name)}</option>`,
          )
          .join("")}</optgroup>`,
    )
    .join(
      "",
    )}</select></div></div><div class="path-layout"><section class="panel"><div class="section-heading"><div><h2>Your learning sequence</h2><p>Unmastered prerequisites first, then your target topic.</p></div><span class="badge neutral">${data.steps.length} step${data.steps.length === 1 ? "" : "s"}</span></div><ol class="path-list">${data.steps.map((step, i) => `<li class="path-step"><span class="step-number" aria-hidden="true">${i + 1}</span><div class="step-content"><h3>${escapeHtml(step.name)}</h3><div>${statusBadge(step.mastery, attempted.get(step.id) > 0)}<span class="field-hint">${escapeHtml(step.subjectName)} · ${decimal(step.mastery)} / 10 mastery</span></div><p>${escapeHtml(topics.find((t) => t.id === step.id)?.description || "")}</p></div></li>`).join("")}</ol></section><aside class="panel context-panel"><h2>Start where it connects</h2><p>${data.rootCauses.length ? "These are your earliest unmastered foundations. Their own prerequisites are already mastered." : "Your target is ready to practice. Revisit it to strengthen your explanation."}</p>${data.rootCauses.map((step) => `<div class="topic-row"><div class="row-detail"><strong>${escapeHtml(step.name)}</strong><small>${escapeHtml(step.subjectName)}</small></div></div>`).join("")}<a class="button primary full" href="#interview">Start adaptive practice ${arrow}</a><hr class="context-divider"><h2>How mastery works</h2><p>Your last three overall scores set your topic mastery.</p><ul><li>Below 5: needs practice</li><li>5–7.5: learning</li><li>Above 7.5: mastered</li></ul><p>Untested topics begin at zero. Mastered prerequisites drop out of the path as you progress.</p></aside></div><section class="catalog-section"><div class="section-heading"><div><h2>The bigger picture</h2><p>Choose any topic to explore its foundations.</p></div></div><div class="topic-grid">${subjects
    .map(
      (s) =>
        `<div class="topic-group"><h3>${escapeHtml(s.name)}</h3>${topics
          .filter((t) => t.subjectId === s.id)
          .map(
            (t) => `<a href="#path/${t.id}">${escapeHtml(t.name)} ${arrow}</a>`,
          )
          .join("")}</div>`,
    )
    .join("")}</div></section>`;
  $("#topic-choice").addEventListener("change", (event) => {
    location.hash = `path/${event.target.value}`;
  });
}

async function route() {
  const v = ++version;
  cleanupRecording();
  let [page, id] = location.hash.slice(1).split("/");
  const token = sessionStorage.getItem("token");
  if (!token) page = page === "register" ? "register" : "login";
  else if (!["dashboard", "interview", "result", "path"].includes(page))
    page = "dashboard";
  const auth = page === "login" || page === "register";
  $("#auth-screen").hidden = !auth;
  $("#app-shell").hidden = auth;
  if (auth) {
    authMode(page === "register");
    document.title = `${registering ? "Create account" : "Log in"} · SkillCoach`;
    return;
  }
  $("#user-name").textContent = sessionStorage.getItem("name") || "Student";
  $("#avatar").textContent = (sessionStorage.getItem("name") || "S")
    .slice(0, 1)
    .toUpperCase();
  const labels = {
    dashboard: "Overview",
    interview: "Practice interview",
    result: "Your feedback",
    path: "My study path",
  };
  $("#page-label").textContent = labels[page];
  document.title = `${labels[page]} · SkillCoach`;
  document.querySelectorAll("[data-nav]").forEach((link) => {
    if (link.dataset.nav === (page === "result" ? "interview" : page))
      link.setAttribute("aria-current", "page");
    else link.removeAttribute("aria-current");
  });
  main.innerHTML =
    '<div class="loading" role="status">Getting your workspace ready…</div>';
  try {
    if (page === "dashboard") await dashboard(v);
    if (page === "interview") await interview(v);
    if (page === "result") await result(id, v);
    if (page === "path") await studyPath(id, v);
    if (v === version) {
      main.focus({ preventScroll: true });
      window.scrollTo(0, 0);
      announce(`${labels[page]} loaded.`);
    }
  } catch (error) {
    if (v !== version) return;
    main.innerHTML = `<div class="page-heading"><div><h1>A small pause.</h1><p>We couldn’t load this part of your workspace.</p></div></div><div class="panel"><p class="error-message" role="alert">${escapeHtml(error.message)}</p><button class="button primary" data-action="retry">Try again</button> <a class="button" href="#dashboard">Back to overview</a></div>`;
  }
}

document.addEventListener("click", async (event) => {
  const button = event.target.closest("[data-action]");
  if (!button) return;
  const action = button.dataset.action;
  try {
    if (action === "auth-login") {
      location.hash = "login";
      authMode(false);
    }
    if (action === "auth-register") {
      location.hash = "register";
      authMode(true);
    }
    if (action === "logout") {
      cleanupRecording();
      sessionStorage.clear();
      location.hash = "login";
    }
    if (action === "new-question") refreshInterview();
    if (action === "retry") route();
    if (action === "mode-type") mode(false);
    if (action === "mode-record") mode(true);
    if (action === "record") await record();
    if (action === "record-again") {
      if (audioUrl) URL.revokeObjectURL(audioUrl);
      audioBlob = null;
      audioUrl = null;
      $("#audio-preview").hidden = true;
      $("#record-again").hidden = true;
      $("#record-status").textContent = "Ready when you are.";
    }
    if (action === "submit-answer") await submitAnswer();
  } catch (error) {
    showError(error);
  }
});
window.addEventListener("hashchange", route);
window.addEventListener("pagehide", cleanupRecording);
$("#today").textContent = new Date().toLocaleDateString(undefined, {
  weekday: "short",
  month: "short",
  day: "numeric",
});
$("#today").dateTime = new Date().toISOString().slice(0, 10);
route();
