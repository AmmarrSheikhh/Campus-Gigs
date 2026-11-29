import { api } from "../model/api.js";

const modal = document.querySelector(".auth-modal");
const loginForm = document.querySelector("#login-form");
const signupForm = document.querySelector("#signup-form");
const heading = document.querySelector("#auth-title");
const demoChips = document.querySelector(".demo-chips");

function openAuth(tab = "login", role = "") {
  modal.classList.add("open");
  modal.setAttribute("aria-hidden","false");
  switchTab(tab);
  loginForm.elements.role.value = role;
  document.body.style.overflow = "hidden";
  setTimeout(() => modal.querySelector("input:not([type=hidden])")?.focus(), 300);
}
function closeAuth() {
  modal.classList.remove("open");
  modal.setAttribute("aria-hidden","true");
  document.body.style.overflow = "";
}
function switchTab(tab) {
  document.querySelectorAll(".auth-tabs button").forEach(b => b.classList.toggle("active", b.dataset.tab === tab));
  loginForm.hidden = tab !== "login";
  signupForm.hidden = tab !== "signup";
  heading.textContent = tab === "login" ? "Welcome back." : "Join Campus Gigs.";
  if (tab === "login") loginForm.elements.role.value = loginForm.elements.role.value || "";
}

document.querySelectorAll("[data-auth]").forEach(b => b.addEventListener("click", () => openAuth(b.dataset.auth)));
document.querySelectorAll("[data-login-role]").forEach(b => b.addEventListener("click", () => openAuth("login", b.dataset.loginRole)));
document.querySelector(".auth-close")?.addEventListener("click", closeAuth);
document.querySelector(".auth-backdrop")?.addEventListener("click", closeAuth);
document.querySelectorAll(".auth-tabs button").forEach(b => b.addEventListener("click", () => switchTab(b.dataset.tab)));

const validEmail = v => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v);
function setFieldError(input, message) {
  input.classList.toggle("invalid", !!message);
  const small = input.closest("label")?.querySelector("small");
  if (small) small.textContent = message || "";
}
function validateLogin() {
  const email = loginForm.elements.email;
  const password = loginForm.elements.password;
  const emailError = !validEmail(email.value) ? "Enter a valid email address" : "";
  const passwordError = password.value.length < 1 ? "Password is required" : "";
  setFieldError(email, emailError);
  setFieldError(password, passwordError);
  loginForm.querySelector(".auth-submit").disabled = !!emailError || !!passwordError;
  return !emailError && !passwordError;
}
loginForm.addEventListener("input", validateLogin);
loginForm.addEventListener("submit", async event => {
  event.preventDefault();
  if (!validateLogin()) return;
  const data = Object.fromEntries(new FormData(loginForm));
  delete data.role;
  const error = loginForm.querySelector("[data-error]");
  error.textContent = "";
  try {
    const session = await api("/api/login",{method:"POST",body:JSON.stringify(data)});
    toast("Signed in securely");
    window.location.assign(session.dashboard);
  } catch (ex) {
    error.textContent = ex.message;
    loginForm.classList.remove("shake");
    void loginForm.offsetWidth;
    loginForm.classList.add("shake");
  }
});

function strength(password) {
  let score = 0;
  if (password.length >= 8) score++;
  if (/[A-Z]/.test(password) && /[a-z]/.test(password)) score++;
  if (/[0-9]/.test(password)) score++;
  if (/[^A-Za-z0-9]/.test(password)) score++;
  return score;
}
function validateSignup() {
  const fullName = signupForm.elements.fullName;
  const email = signupForm.elements.email;
  const password = signupForm.elements.password;
  const confirm = signupForm.elements.confirmPassword;
  setFieldError(fullName, fullName.value.trim().length < 2 ? "Enter your full name" : "");
  setFieldError(email, !validEmail(email.value) ? "Enter a valid email address" : "");
  setFieldError(password, password.value.length < 8 ? "Use at least 8 characters" : "");
  setFieldError(confirm, confirm.value !== password.value || !confirm.value ? "Passwords do not match" : "");
  const score = strength(password.value);
  const meter = signupForm.querySelector(".strength i");
  meter.style.width = `${score * 25}%`;
  meter.style.background = score < 2 ? "#c33726" : score < 4 ? "#d4a017" : "#5e8c24";
  const invalid = [fullName,email,password,confirm].some(i => i.classList.contains("invalid"));
  signupForm.querySelector(".auth-submit").disabled = invalid;
  return !invalid;
}
signupForm.addEventListener("input", validateSignup);
signupForm.addEventListener("submit", async event => {
  event.preventDefault();
  if (!validateSignup()) return;
  const data = Object.fromEntries(new FormData(signupForm));
  data.department = "";
  data.campusBlock = "";
  const error = signupForm.querySelector("[data-error]");
  try {
    const session = await api("/api/register",{method:"POST",body:JSON.stringify(data)});
    toast("Account created");
    window.location.assign(session.dashboard);
  } catch (ex) {
    error.textContent = ex.message;
  }
});
signupForm.elements.confirmPassword?.addEventListener("input", validateSignup);

document.querySelector(".password-eye")?.addEventListener("click", event => {
  const input = loginForm.elements.password;
  input.type = input.type === "password" ? "text" : "password";
  event.currentTarget.textContent = input.type === "password" ? "SHOW" : "HIDE";
});

if (new URLSearchParams(location.search).has("demo")) demoChips.hidden = false;
const demos = {
  CLIENT:["client@campusgigs.local","Client@123"],
  FREELANCER:["freelancer@campusgigs.local","Freelancer@123"],
  ADMINISTRATOR:["admin@campusgigs.local","Admin@123"]
};
document.querySelectorAll("[data-demo]").forEach(b => b.addEventListener("click", () => {
  switchTab("login");
  loginForm.elements.email.value = demos[b.dataset.demo][0];
  loginForm.elements.password.value = demos[b.dataset.demo][1];
  validateLogin();
}));

document.addEventListener("keydown", event => {
  if (event.key === "Escape") closeAuth();
  if (event.key === "Enter" && document.activeElement === document.body && modal.classList.contains("open") === false) openAuth("login");
});

function toast(message) {
  const region = document.querySelector(".toast-region");
  const el = document.createElement("div");
  el.className = "toast";
  el.textContent = message;
  region.append(el);
  setTimeout(() => el.remove(), 3200);
}

const progress = document.querySelector(".scroll-progress span");
const header = document.querySelector(".site-header");
function onScroll() {
  const max = document.documentElement.scrollHeight - innerHeight;
  progress.style.width = `${max > 0 ? scrollY / max * 100 : 0}%`;
  header.classList.toggle("scrolled", scrollY > 30);
  const current = [...document.querySelectorAll(".desktop-nav a")].find(a => {
    const target = document.querySelector(a.getAttribute("href"));
    if (!target) return false;
    const rect = target.getBoundingClientRect();
    return rect.top <= 160 && rect.bottom >= 160;
  });
  document.querySelectorAll(".desktop-nav a").forEach(a => a.classList.toggle("active", a === current));
  const timeline = document.querySelector(".timeline");
  if (timeline) {
    const rect = timeline.getBoundingClientRect();
    const line = document.querySelector(".timeline-line span");
    const pct = Math.max(0, Math.min(1, (innerHeight - rect.top) / (rect.height + innerHeight)));
    line.style.height = `${pct * 100}%`;
  }
}
addEventListener("scroll", onScroll,{passive:true});
onScroll();

const revealObserver = new IntersectionObserver(entries => entries.forEach(entry => {
  if (entry.isIntersecting) entry.target.classList.add("visible");
}),{threshold:.15});
document.querySelectorAll("[data-reveal]").forEach(el => revealObserver.observe(el));

const countObserver = new IntersectionObserver(entries => entries.forEach(entry => {
  if (!entry.isIntersecting) return;
  const el = entry.target;
  const target = Number(el.dataset.count);
  const start = performance.now();
  function tick(now) {
    const p = Math.min(1,(now-start)/1500);
    el.textContent = Math.round(target*(1-Math.pow(1-p,3))).toLocaleString();
    if (p < 1) requestAnimationFrame(tick);
  }
  requestAnimationFrame(tick);
  countObserver.unobserve(el);
}),{threshold:.5});
document.querySelectorAll("[data-count]").forEach(el => countObserver.observe(el));

document.querySelectorAll(".story-panel").forEach(() => {});
const story = document.querySelector(".story-panel");
const stories = {
  "Escrow protection":"Rewards are locked by the client when a gig is posted. The amount remains reserved until approval or an administrator resolution.",
  "Skill filtering":"Freelancers browse by skill, reward and deadline. Clients receive applications that match the work they need.",
  "Dispute resolution":"A dispute freezes the held escrow. Administrators can release it, refund it or split it with a live allocation.",
  "Transaction ledger":"Each lock, release, refund and payout is recorded as an append-only ledger event for accountability.",
  "Offline snapshots":"Administrators can export activity snapshots and safely restore them when needed.",
  "Secure accounts":"Authentication uses server-held sessions. The backend role guard decides which dashboard and actions are allowed."
};
document.querySelectorAll("[data-story]").forEach(b => b.addEventListener("click", () => {
  story.querySelector("h2").textContent = b.dataset.story;
  story.querySelector(".story-body").textContent = stories[b.dataset.story];
  story.classList.add("open");
  story.setAttribute("aria-hidden","false");
}));
document.querySelector(".story-close")?.addEventListener("click", () => {story.classList.remove("open");story.setAttribute("aria-hidden","true");});

document.querySelectorAll("[data-escrow]").forEach(b => b.addEventListener("click", () => {
  document.querySelectorAll("[data-escrow]").forEach(x => x.classList.toggle("active",x===b));
  const stage = document.querySelector(".escrow-stage");
  stage.classList.toggle("disputed",b.dataset.escrow==="dispute");
  document.querySelector(".vault-door span").textContent = b.dataset.escrow==="dispute" ? "FROZEN" : "HELD";
}));

const menu = document.querySelector(".menu-button");
const mobileMenu = document.querySelector(".mobile-menu");
menu?.addEventListener("click", () => {
  const open = mobileMenu.classList.toggle("open");
  menu.setAttribute("aria-expanded",String(open));
  mobileMenu.setAttribute("aria-hidden",String(!open));
});
mobileMenu?.querySelectorAll("a").forEach(a => a.addEventListener("click",()=>mobileMenu.classList.remove("open")));

const soundToggle = document.querySelector(".sound-toggle");
let audioContext = null;
function blip(frequency=440,duration=.06) {
  if (!audioContext) return;
  const osc = audioContext.createOscillator();
  const gain = audioContext.createGain();
  osc.frequency.value=frequency; osc.type="square";
  gain.gain.setValueAtTime(.025,audioContext.currentTime);
  gain.gain.exponentialRampToValueAtTime(.001,audioContext.currentTime+duration);
  osc.connect(gain).connect(audioContext.destination);osc.start();osc.stop(audioContext.currentTime+duration);
}
soundToggle?.addEventListener("click", () => {
  audioContext ||= new (window.AudioContext||window.webkitAudioContext)();
  const enabled = soundToggle.getAttribute("aria-pressed") !== "true";
  soundToggle.setAttribute("aria-pressed",String(enabled));
  soundToggle.textContent = enabled ? "SOUND ON" : "SOUND OFF";
  if (enabled) blip(660,.08);
});

const canvas = document.querySelector(".hero-canvas");
if (canvas) {
  const ctx = canvas.getContext("2d");
  const cubes = Array.from({length:18},(_,i)=>({x:Math.random(),y:Math.random(),r:8+Math.random()*16,s:.00008*(i%3+1),a:Math.random()*Math.PI}));
  function draw(t) {
    const dpr = Math.min(devicePixelRatio,2);
    if (canvas.width !== canvas.clientWidth*dpr) {
      canvas.width=canvas.clientWidth*dpr;canvas.height=canvas.clientHeight*dpr;
    }
    ctx.clearRect(0,0,canvas.width,canvas.height);
    ctx.save();ctx.scale(dpr,dpr);
    cubes.forEach(c=>{
      c.y=(c.y+t*c.s)%1.15;
      const x=c.x*canvas.clientWidth,y=c.y*canvas.clientHeight;
      ctx.save();ctx.translate(x,y);ctx.rotate(c.a+t*.00012);
      ctx.strokeStyle="rgba(186,255,41,.14)";ctx.strokeRect(-c.r/2,-c.r/2,c.r,c.r);
      ctx.restore();
    });
    ctx.restore();
    if (!document.hidden) requestAnimationFrame(draw);
  }
  if (!matchMedia("(prefers-reduced-motion: reduce)").matches) requestAnimationFrame(draw);
}
