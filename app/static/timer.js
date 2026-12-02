/* Temporizador de concentración (HU4). Estados: detenido | corriendo | pausado | finalizado */
(function () {
  "use strict";
  var MAX_MINUTES = 999, MAX_SECONDS = 59;
  var $ = function (id) { return document.getElementById(id); };
  var LABELS = { detenido: "Detenido", corriendo: "Corriendo", pausado: "Pausado", finalizado: "Finalizado" };

  var state = "detenido", initialMs = 0, remainingMs = 0, endAt = 0, ticker = null;

  function pad(n) { return (n < 10 ? "0" : "") + n; }

  function render() {
    var totalSeconds = Math.max(0, Math.ceil(remainingMs / 1000));
    $("timer-display").textContent = pad(Math.floor(totalSeconds / 60)) + ":" + pad(totalSeconds % 60);
    var status = $("timer-status");
    status.textContent = LABELS[state];
    status.setAttribute("data-state", state);
  }

  function showError(msg) { var e = $("timer-error"); e.textContent = msg; e.hidden = false; }
  function clearError() { var e = $("timer-error"); e.textContent = ""; e.hidden = true; }

  /* Devuelve milisegundos o lanza Error con el mensaje para el usuario. */
  function readDuration() {
    var rawM = $("timer-minutes").value.trim(), rawS = $("timer-seconds").value.trim();
    var parts = [[rawM, MAX_MINUTES, "Minutos"], [rawS, MAX_SECONDS, "Segundos"]];
    var values = parts.map(function (p) {
      if (p[0] === "") return 0;
      if (/^-\d+$/.test(p[0])) throw new Error("La duración debe ser mayor que cero");
      if (!/^\d+$/.test(p[0])) throw new Error("La duración solo admite números enteros");
      var n = parseInt(p[0], 10);
      if (n > p[1]) throw new Error(p[2] + ": el máximo es " + p[1]);
      return n;
    });
    var total = values[0] * 60 + values[1];
    if (total <= 0) throw new Error("La duración debe ser mayor que cero");
    return total * 1000;
  }

  function stopTicker() { if (ticker !== null) { clearInterval(ticker); ticker = null; } }

  function tick() {
    remainingMs = Math.max(0, endAt - Date.now());
    if (remainingMs === 0) { finish(); return; }
    render();
  }

  function finish() {
    stopTicker();
    remainingMs = 0;
    state = "finalizado";
    render();
    $("timer-notification").hidden = false;
    document.title = "¡Sesión terminada! · MyMind Web";
  }

  function run() {
    state = "corriendo";
    endAt = Date.now() + remainingMs;
    stopTicker();
    ticker = setInterval(tick, 100);
    render();
  }

  function start() {
    if (state === "corriendo" || state === "pausado") return;   /* ya hay una cuenta activa */
    clearError();
    var ms;
    try { ms = readDuration(); } catch (e) { showError(e.message); return; }
    $("timer-notification").hidden = true;
    initialMs = ms; remainingMs = ms;
    run();
  }

  function pause() {
    if (state !== "corriendo") return;                          /* idempotente */
    remainingMs = Math.max(0, endAt - Date.now());
    stopTicker();
    state = "pausado";
    render();
  }

  function resume() {
    if (state !== "pausado") return;
    run();
  }

  function reset() {
    stopTicker();
    clearError();
    $("timer-notification").hidden = true;
    remainingMs = initialMs;
    state = "detenido";
    render();
  }

  $("btn-timer-start").addEventListener("click", start);
  $("btn-timer-pause").addEventListener("click", pause);
  $("btn-timer-resume").addEventListener("click", resume);
  $("btn-timer-reset").addEventListener("click", reset);
  render();
})();
