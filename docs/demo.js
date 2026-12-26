// The TV on the page. It follows the behaviour of the real app, but its minutes pass much faster.
const tv = document.querySelector(".tv");
const panel = document.querySelector(".panel");
const statusLine = document.querySelector(".panel-status");
const list = document.querySelector(".options");
const picker = document.querySelector(".picker");
const notice = document.querySelector(".notice");
const hint = document.querySelector(".hint");

const RUN_TIME = 7000; // how long any timer takes here, in milliseconds
const NOTICE_SECONDS = 5;
const VIDEO_LEFT = 24 * 60 + 10;

const state = { open: true, picking: false, selected: 0, custom: 45, timer: null, notice: 0, off: false };

const minutes = (count) => `${count} ${count === 1 ? "minute" : "minutes"}`;

function clock(seconds) {
  const total = Math.ceil(seconds);
  const pad = (value) => String(value).padStart(2, "0");
  const hours = Math.floor(total / 3600);
  const rest = `${hours ? pad(Math.floor(total / 60) % 60) : Math.floor(total / 60)}:${pad(total % 60)}`;
  return hours ? `${hours}:${rest}` : rest;
}

function options() {
  const start = (seconds, atEnd = false) => () => {
    state.timer = { seconds, atEnd, progress: 0 };
    close();
  };
  return [
    ...(state.timer ? [{ icon: "cancel", label: "Cancel timer", run: () => { state.timer = null; close(); } }] : []),
    { icon: "end", label: "When this ends", detail: `${clock(VIDEO_LEFT)} left`, run: start(VIDEO_LEFT, true) },
    ...[15, 30, 60].map((time) => ({ icon: "timer", label: minutes(time), run: start(time * 60) })),
    { icon: "custom", label: "Custom time", run: () => { state.picking = true; } },
  ];
}

function close() {
  state.open = false;
  state.picking = false;
}

function press(key) {
  if (state.off) {
    state.off = false;
  } else if (state.notice) {
    state.notice = 0;
    state.timer = null;
  } else if (key === "shortcut") {
    if (state.open) close();
    else Object.assign(state, { open: true, selected: 0 });
  } else if (state.open && state.picking) {
    pressInPicker(key);
  } else if (state.open) {
    pressInList(key);
  }
  render();
}

function pressInPicker(key) {
  const change = {
    up: () => (Math.floor(state.custom / 5) + 1) * 5,
    down: () => Math.floor((state.custom - 1) / 5) * 5,
    left: () => state.custom - 1,
    right: () => state.custom + 1,
  }[key];
  if (change) state.custom = Math.min(600, Math.max(1, change()));
  if (key === "back") state.picking = false;
  if (key === "ok") {
    state.timer = { seconds: state.custom * 60, atEnd: false, progress: 0 };
    close();
  }
}

function pressInList(key) {
  const all = options();
  if (key === "up") state.selected = Math.max(0, state.selected - 1);
  if (key === "down") state.selected = Math.min(all.length - 1, state.selected + 1);
  if (key === "back") close();
  if (key === "ok") all[state.selected].run();
}

function icon(name) {
  const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("class", "icon");
  const use = document.createElementNS("http://www.w3.org/2000/svg", "use");
  use.setAttribute("href", `#icon-${name}`);
  svg.append(use);
  return svg;
}

function row(option, index) {
  const item = document.createElement("li");
  item.classList.toggle("selected", index === state.selected);
  const label = document.createElement("span");
  label.textContent = option.label;
  if (option.detail) {
    const detail = document.createElement("small");
    detail.textContent = option.detail;
    label.append(detail);
  }
  item.append(icon(option.icon), label);
  return item;
}

function render() {
  const { timer } = state;
  tv.classList.toggle("off", state.off);
  panel.classList.toggle("closed", !state.open);
  statusLine.textContent = !timer ? "No timer set"
    : timer.atEnd ? "Sleeping when this ends"
    : `Sleeping in ${clock(timer.seconds * (1 - timer.progress))}`;

  list.hidden = state.picking;
  picker.hidden = !state.picking;
  picker.querySelector("b").textContent = minutes(state.custom);
  if (state.open && !state.picking) {
    list.replaceChildren(...options().map(row));
    const selected = list.children[state.selected];
    list.scrollTop = selected.offsetTop - list.offsetTop - (list.clientHeight - selected.offsetHeight) / 2;
  }

  notice.hidden = !state.notice;
  notice.querySelector("span").textContent = `Going to sleep in ${state.notice}`;

  const text = hintText();
  if (hint.textContent !== text) hint.textContent = text;
}

function hintText() {
  if (state.off) return "The Chromecast and the TV are off. Good night. Press any button to wake them.";
  if (state.notice) return "Still awake? Any button on the remote cancels the timer.";
  if (state.picking) return "Up and down change the time by 5 minutes, left and right by 1. OK starts the timer.";
  if (state.open) return "Try it: use the arrows and OK on the remote. The dark button opens and closes the panel.";
  if (state.timer) return "The timer is running, a lot faster than on your own TV. Press the dark button to change or cancel it.";
  return "Press the dark button on the remote to open the sleep timer.";
}

let last = performance.now();
let noticeTime = 0;

// The clock stands still while the panel is open, so there is time to look around.
setInterval(() => {
  const now = performance.now();
  const passed = now - last;
  last = now;
  if (!state.timer || state.open || document.hidden) return;

  if (!state.notice) {
    state.timer.progress += passed / RUN_TIME;
    if (state.timer.progress < 1) return;
    noticeTime = NOTICE_SECONDS * 1000;
  } else {
    noticeTime -= passed;
  }
  state.notice = Math.ceil(noticeTime / 1000);
  if (noticeTime <= 0) Object.assign(state, { notice: 0, timer: null, off: true });
  render();
}, 200);

const demo = document.querySelector(".demo");
demo.addEventListener("click", (event) => {
  const key = event.target.closest("[data-key]")?.dataset.key;
  if (key) press(key);
});
demo.addEventListener("keydown", (event) => {
  const key = { ArrowUp: "up", ArrowDown: "down", ArrowLeft: "left", ArrowRight: "right", Escape: "back" }[event.key];
  if (!key) return;
  event.preventDefault();
  press(key);
});

for (const button of document.querySelectorAll(".copy")) {
  button.addEventListener("click", async () => {
    await navigator.clipboard.writeText(button.parentElement.querySelector("code").textContent);
    button.textContent = "Copied";
    setTimeout(() => { button.textContent = "Copy"; }, 1500);
  });
}

if (!/Windows/.test(navigator.userAgent) && /Mac|Linux/.test(navigator.userAgent) && !/Android|iPhone|iPad/.test(navigator.userAgent)) {
  document.querySelector('[value="unix"]').checked = true;
}

render();
