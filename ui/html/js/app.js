"use strict";

const $ = (id) => document.getElementById(id);

let conversationId = null;
let credentials = null;

function authHeader() {
  if (!credentials) return undefined;
  return "Basic " + btoa(`${credentials.username}:${credentials.password}`);
}

function showStatus(message, type = "") {
  const status = $("authStatus");
  status.className = `status ${type}`;
  status.textContent = message;
}

async function signIn(username, password) {
  const response = await fetch("/api/v1/auth/me", {
    headers: { Authorization: "Basic " + btoa(`${username}:${password}`) },
  });
  if (!response.ok) throw new Error(response.status === 401 ? "Неверный логин или пароль." : `Ошибка входа (${response.status}).`);
  const account = await response.json();
  credentials = { username, password };
  $("whoami").textContent = `Вы вошли как ${account.username}. Аккаунт действует до ${new Date(account.expiresAt).toLocaleString("ru-RU")}.`;
  $("authPanel").hidden = true;
  $("appPanel").hidden = false;
  $("credentialsNotice").hidden = true;
  showStatus("");
  $("modelInfo").textContent = "";
  try {
    const infoResponse = await fetch("/api/v1/rag/model-info", { headers: { Authorization: authHeader() } });
    if (!infoResponse.ok) return;
    const info = await infoResponse.json();
    if (!credentials || credentials.username !== username) return;
    $("modelInfo").textContent = `Ответы: ${info.chatModel || info.chatProvider}. Поиск: ${info.embeddingModel || info.embeddingProvider}, ${info.dimensions} измерений. Модели задаёт администратор.${info.chatProvider === "openai" || info.embeddingProvider === "openai" ? " Данные передаются OpenAI." : ""}`;
  } catch {
    // Model information is optional for the demo.
  }
}

$("loginForm").addEventListener("submit", async (event) => {
  event.preventDefault();
  $("loginBtn").disabled = true;
  try {
    await signIn($("username").value.trim(), $("password").value);
  } catch (error) {
    showStatus(error.message, "error");
  } finally {
    $("loginBtn").disabled = false;
  }
});

$("createAccount").addEventListener("click", async () => {
  const button = $("createAccount");
  button.disabled = true;
  showStatus("Создаём временный аккаунт…");
  try {
    const response = await fetch("/api/v1/auth/temporary", { method: "POST" });
    if (!response.ok) throw new Error(`Не удалось создать аккаунт (${response.status}).`);
    const account = await response.json();
    $("username").value = account.username;
    $("password").value = account.password;
    $("createdUsername").value = account.username;
    $("createdPassword").value = account.password;
    $("credentialsNotice").hidden = false;
    showStatus("Аккаунт создан. Сохраните логин и пароль, затем нажмите «Войти».", "ok");
    $("createdUsername").focus();
  } catch (error) {
    showStatus(error.message, "error");
  } finally {
    button.disabled = false;
  }
});

$("copyCredentials").addEventListener("click", async () => {
  const text = `Логин: ${$("createdUsername").value}\nПароль: ${$("createdPassword").value}`;
  try {
    await navigator.clipboard.writeText(text);
    $("copyStatus").className = "status small ok";
    $("copyStatus").textContent = "Данные скопированы.";
  } catch {
    $("copyStatus").className = "status small error";
    $("copyStatus").textContent = "Не удалось скопировать. Выделите логин и пароль и скопируйте вручную.";
  }
});

$("logoutBtn").addEventListener("click", () => {
  credentials = null;
  $("modelInfo").textContent = "";
  conversationId = null;
  $("appPanel").hidden = true;
  $("authPanel").hidden = false;
  $("loginForm").reset();
  $("createdUsername").value = "";
  $("createdPassword").value = "";
  $("credentialsNotice").hidden = true;
  $("answer").textContent = "";
  $("sources").replaceChildren();
  $("timings").textContent = "";
  showStatus("");
});

function setConversation(id) {
  conversationId = id;
  $("conversationId").textContent = id || "new";
}

$("resetConv").addEventListener("click", () => setConversation(null));

$("uploadForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const file = $("file").files[0];
  const status = $("uploadStatus");
  if (!file) return;
  const extension = file.name.split(".").pop().toLowerCase();
  const mimeTypes = { pdf: "application/pdf", txt: "text/plain", md: "text/markdown" };
  if (!Object.hasOwn(mimeTypes, extension) || file.size === 0 || file.size > 10 * 1024 * 1024) {
    status.className = "status error";
    status.textContent = "Выберите непустой PDF, TXT или Markdown размером до 10 МиБ.";
    return;
  }
  status.className = "status";
  status.textContent = "Uploading…";
  const body = new FormData();
  body.append("file", new Blob([file], { type: mimeTypes[extension] }), file.name);
  try {
    const res = await fetch("/api/v1/documents", {
      method: "POST",
      headers: { Authorization: authHeader() },
      body,
    });
    if (res.status === 202) {
      const json = await res.json();
      status.className = "status ok";
      status.textContent = `Accepted (documentId ${json.id ?? "?"}). Indexing…`;
    } else if (res.status === 401 || res.status === 403) {
      status.className = "status error";
      status.textContent = `Нет доступа (${res.status}). Войдите в аккаунт заново.`;
    } else {
      status.className = "status error";
      status.textContent = `Upload failed (${res.status}): ${await res.text()}`;
    }
  } catch (err) {
    status.className = "status error";
    status.textContent = `Upload error: ${err}`;
  }
});

$("chatForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const question = $("question").value.trim();
  if (!question) return;

  const answerEl = $("answer");
  const sourcesEl = $("sources");
  const timingsEl = $("timings");
  const errorEl = $("chatError");
  answerEl.textContent = "";
  sourcesEl.innerHTML = "";
  timingsEl.textContent = "";
  errorEl.textContent = "";
  $("askBtn").disabled = true;

  try {
    const res = await fetch("/api/v1/rag/chat", {
      method: "POST",
      headers: {
        Authorization: authHeader(),
        "Content-Type": "application/json",
        Accept: "application/x-ndjson",
      },
      body: JSON.stringify({ conversationId, question }),
    });

    if (!res.ok) {
      errorEl.textContent = `Request failed (${res.status}): ${await res.text()}`;
      return;
    }

    const reader = res.body.getReader();
    const decoder = new TextDecoder();
    let buffer = "";

    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      let nl;
      while ((nl = buffer.indexOf("\n")) >= 0) {
        const line = buffer.slice(0, nl).trim();
        buffer = buffer.slice(nl + 1);
        if (line) handleChunk(JSON.parse(line), { answerEl, sourcesEl, timingsEl, errorEl });
      }
    }
  } catch (err) {
    errorEl.textContent = `Stream error: ${err}`;
  } finally {
    $("askBtn").disabled = false;
  }
});

function handleChunk(chunk, els) {
  switch (chunk.type) {
    case "META":
      setConversation(chunk.conversationId);
      break;
    case "SOURCES":
      renderSources(chunk.sources || [], els.sourcesEl);
      break;
    case "DELTA":
      els.answerEl.textContent += chunk.content || "";
      break;
    case "DONE":
      els.timingsEl.textContent = JSON.stringify(chunk.timings, null, 2);
      break;
    case "ERROR":
      els.errorEl.textContent = chunk.content || "Unknown error";
      break;
  }
}

function renderSources(sources, el) {
  el.innerHTML = "";
  if (sources.length === 0) {
    el.innerHTML = "<li class='muted'>No relevant sources found.</li>";
    return;
  }
  for (const s of sources) {
    const li = document.createElement("li");
    const name = s.fileName ? escapeHtml(s.fileName) : `<code>${s.documentId}</code>`;
    const title = s.link
      ? `<a href="${escapeHtml(s.link)}" target="_blank" rel="noopener">${name}</a>`
      : name;
    li.innerHTML =
      `${title} · chunk ${s.chunkIndex} ` +
      `· <span class="score">score ${s.score.toFixed(3)}</span>` +
      `<span class="snippet">${escapeHtml(s.snippet)}</span>`;
    el.appendChild(li);
  }
}

function escapeHtml(str) {
  return (str || "").replace(/[&<>"']/g, (c) =>
    ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}
