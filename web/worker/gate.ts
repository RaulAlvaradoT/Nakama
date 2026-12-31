export function renderRobotsTxt(): string {
  return "User-agent: *\nDisallow: /\n";
}

export function renderGatePage(nonce: string): string {
  const dots = Array.from({ length: 8 }, () => '<span class="dot"></span>').join("");
  const keys = ["1", "2", "3", "4", "5", "6", "7", "8", "9"]
    .map((digit) => `<button type="button" class="key" data-digit="${digit}">${digit}</button>`)
    .join("");

  return `<!doctype html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex, nofollow, noarchive">
<meta name="theme-color" content="#07080A">
<title>Nakama · Acceso</title>
<link rel="icon" href="data:,">
<style nonce="${nonce}">
  :root {
    --bg: #07080a;
    --surface: #11151b;
    --surface-2: #171c24;
    --red: #e11d2e;
    --cyan: #6ee7f9;
    --gold: #f6c453;
    --text: #f4f0e8;
    --muted: #9aa3af;
  }
  * { box-sizing: border-box; }
  html, body { height: 100%; margin: 0; }
  body {
    min-height: 100dvh;
    display: grid;
    place-items: center;
    padding: 24px 16px;
    color: var(--text);
    background:
      radial-gradient(900px 520px at 12% -10%, rgba(225, 29, 46, 0.22), transparent 62%),
      radial-gradient(820px 560px at 100% 110%, rgba(110, 231, 249, 0.16), transparent 60%),
      linear-gradient(180deg, #050608 0%, #0a0d12 55%, #07080a 100%);
    font-family: "Segoe UI", system-ui, -apple-system, Roboto, Arial, sans-serif;
  }
  body::before {
    content: "";
    position: fixed;
    inset: 0;
    pointer-events: none;
    opacity: 0.16;
    background-image: repeating-linear-gradient(115deg, transparent 0 22px, rgba(244, 240, 232, 0.08) 22px 23px);
    mask-image: linear-gradient(180deg, transparent, #000 35%, transparent 90%);
  }
  .shell { width: min(100%, 430px); position: relative; z-index: 1; }
  .panel {
    padding: 30px 28px 26px;
    border-radius: 18px;
    border: 1px solid rgba(244, 240, 232, 0.12);
    background: linear-gradient(160deg, rgba(23, 28, 36, 0.94), rgba(13, 16, 21, 0.97));
    box-shadow: 0 28px 80px rgba(0, 0, 0, 0.55), inset 0 1px 0 rgba(255, 255, 255, 0.05);
    text-align: center;
  }
  .gate-logo {
    display: block;
    width: 72px;
    height: 72px;
    margin: 0 auto 14px;
    border-radius: 18px;
    object-fit: cover;
    border: 1px solid rgba(244, 240, 232, 0.14);
  }
  .brand {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 10px;
    margin-bottom: 14px;
    color: var(--cyan);
    font-size: 11px;
    font-weight: 700;
    letter-spacing: 0.24em;
    text-transform: uppercase;
  }
  .brand::before {
    content: "";
    width: 26px;
    height: 3px;
    border-radius: 99px;
    background: linear-gradient(90deg, var(--red), var(--gold));
  }
  h1 {
    margin: 0;
    font-family: "Arial Narrow", Impact, Haettenschweiler, "Franklin Gothic Bold", sans-serif;
    font-size: clamp(56px, 16vw, 76px);
    line-height: 0.86;
    letter-spacing: 0.04em;
    text-transform: uppercase;
    color: var(--text);
    text-shadow: 0 4px 0 rgba(225, 29, 46, 0.42);
  }
  .hint { margin: 14px 0 24px; color: var(--muted); font-size: 13px; line-height: 1.5; }
  .pin-wrap { position: relative; display: block; cursor: text; }
  .pin-display {
    display: grid;
    grid-template-columns: repeat(8, 1fr);
    gap: 8px;
    padding: 14px 12px;
    border-radius: 10px;
    border: 1px solid rgba(244, 240, 232, 0.14);
    background: #0a0d12;
  }
  .dot {
    width: 10px;
    height: 10px;
    margin: auto;
    border-radius: 50%;
    border: 1px solid rgba(154, 163, 175, 0.75);
    transition: transform 120ms ease, background-color 120ms ease, border-color 120ms ease;
  }
  .dot.filled { background: var(--cyan); border-color: var(--cyan); transform: scale(1.25); }
  .pin-input {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    opacity: 0;
    border: 0;
    font-size: 16px;
    cursor: text;
  }
  .pin-wrap:focus-within .pin-display { border-color: var(--cyan); box-shadow: 0 0 0 3px rgba(110, 231, 249, 0.16); }
  .message {
    min-height: 20px;
    margin: 12px 2px 0;
    font-size: 12px;
    font-weight: 600;
    color: #ff8a95;
  }
  .keypad {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 9px;
    margin-top: 18px;
  }
  .key {
    min-height: 52px;
    border-radius: 10px;
    border: 1px solid rgba(244, 240, 232, 0.12);
    background: var(--surface-2);
    color: var(--text);
    font: 600 20px/1 "Segoe UI", system-ui, sans-serif;
    cursor: pointer;
    transition: transform 80ms ease, border-color 120ms ease, background-color 120ms ease;
  }
  .key:hover { border-color: rgba(110, 231, 249, 0.55); background: #1c232d; }
  .key:active { transform: translateY(1px); }
  .key:focus-visible { outline: 3px solid var(--cyan); outline-offset: 2px; }
  .key.submit {
    background: linear-gradient(180deg, var(--red), #b31221);
    border-color: rgba(255, 255, 255, 0.16);
    font-size: 13px;
    letter-spacing: 0.04em;
  }
  .key.back { font-size: 12px; color: var(--muted); }
  .key:disabled { opacity: 0.42; cursor: not-allowed; }
  .footer { margin-top: 18px; text-align: center; color: rgba(154, 163, 175, 0.72); font-size: 11px; }
  .sr-only {
    position: absolute;
    width: 1px;
    height: 1px;
    padding: 0;
    margin: -1px;
    overflow: hidden;
    clip: rect(0, 0, 0, 0);
    white-space: nowrap;
    border: 0;
  }
  @media (prefers-reduced-motion: reduce) {
    * { transition: none !important; }
  }
</style>
</head>
<body>
<main class="shell">
  <section class="panel" aria-labelledby="gate-title">
    <img class="gate-logo" src="/brand/logo.png" alt="" width="72" height="72">
    <div class="brand">Acceso privado</div>
    <h1 id="gate-title">Nakama</h1>
    <p class="hint">Introduce el PIN de 8 dígitos que te compartieron.</p>
    <form id="form" novalidate>
      <label class="pin-wrap" id="pin-wrap" for="pin">
        <span class="pin-display" id="pin-display" aria-hidden="true">${dots}</span>
        <input class="pin-input" id="pin" name="pin" type="password" inputmode="numeric" pattern="[0-9]*" maxlength="8" autocomplete="off" aria-label="PIN de 8 dígitos" autofocus>
      </label>
      <p class="message" id="message" role="alert" aria-live="assertive"></p>
      <div class="keypad" id="keypad" aria-label="Teclado numérico">
        ${keys}
        <button type="button" class="key back" data-action="back">Borrar</button>
        <button type="button" class="key" data-digit="0">0</button>
        <button type="submit" class="key submit" id="submit" data-action="submit" disabled>Entrar</button>
      </div>
    </form>
    <p class="footer">Solo para amigos con invitación</p>
  </section>
</main>
<script nonce="${nonce}">
(function () {
  var form = document.getElementById("form");
  var input = document.getElementById("pin");
  var dots = document.querySelectorAll(".dot");
  var submit = document.getElementById("submit");
  var message = document.getElementById("message");
  var keypad = document.getElementById("keypad");
  var pinWrap = document.getElementById("pin-wrap");
  var busy = false;

  function syncDots() {
    var value = input.value.replace(/\\D/g, "").slice(0, 8);
    if (input.value !== value) input.value = value;
    for (var index = 0; index < dots.length; index += 1) {
      dots[index].classList.toggle("filled", index < value.length);
    }
    submit.disabled = busy || value.length !== 8;
  }

  function setMessage(text) {
    message.textContent = text;
  }

  input.addEventListener("input", syncDots);
  form.addEventListener("submit", function (event) {
    event.preventDefault();
    if (busy || input.value.length !== 8) return;
    busy = true;
    setMessage("");
    syncDots();
    fetch("/api/login", {
      method: "POST",
      credentials: "same-origin",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ pin: input.value })
    }).then(function (response) {
      if (response.ok) {
        window.location.reload();
        return;
      }
      if (response.status === 429) {
        setMessage("Demasiados intentos. Espera un minuto.");
      } else if (response.status === 401) {
        setMessage("PIN incorrecto");
        input.value = "";
      } else {
        setMessage("No se pudo validar el PIN. Inténtalo de nuevo.");
      }
      busy = false;
      syncDots();
      input.focus();
    }).catch(function () {
      setMessage("No se pudo conectar. Inténtalo de nuevo.");
      busy = false;
      syncDots();
      input.focus();
    });
  });

  keypad.addEventListener("click", function (event) {
    var target = event.target.closest("button");
    if (!target) return;
    if (target.dataset.digit) {
      if (input.value.length < 8) {
        input.value += target.dataset.digit;
        syncDots();
      }
    } else if (target.dataset.action === "back") {
      input.value = input.value.slice(0, -1);
      syncDots();
    } else if (target.dataset.action === "submit") {
      if (form.requestSubmit) form.requestSubmit();
      else form.dispatchEvent(new Event("submit", { cancelable: true }));
    }
    input.focus();
  });

  pinWrap.addEventListener("click", function () {
    input.focus();
  });

  syncDots();
})();
</script>
</body>
</html>`;
}
