import { api } from "../model/api.js";
import { motion } from "./motion.js";

const motionStyle = document.documentElement.style;
motionStyle.setProperty("--fast", `${motion.fast}ms`);
motionStyle.setProperty("--base", `${motion.base}ms`);
motionStyle.setProperty("--slow", `${motion.slow}ms`);
motionStyle.setProperty("--ease", motion.easeEnter);
motionStyle.setProperty("--ease-transition", motion.easeTransition);

const modal = document.querySelector(".auth-modal");
const loginForm = document.querySelector("#login-form");
const forgotForm = document.querySelector("#forgot-form");
const signupForm = document.querySelector("#signup-form");
const authTabs = document.querySelector(".auth-tabs");
const heading = document.querySelector("#auth-title");
const maximizeButton = document.querySelector(".auth-maximize");
const demoChips = document.querySelector(".demo-chips");
const cover = document.querySelector("#experience-cover");
const main = document.querySelector("#main");
const headerElement = document.querySelector(".site-header");
const reducedMotionQuery = window.matchMedia("(prefers-reduced-motion: reduce)");
let lastAuthTrigger = null;
let authFocusTimer = 0;

let introTimer = 0;
let fragmentFrame = 0;
let fragmentCanvas = cover?.querySelector(".cube-fragments");
let introCube = null;

function disposeIntroCube() {
  introCube?.dispose();
  introCube = null;
}

function setLoaderProgress(value) {
  const percent = Math.max(0, Math.min(100, Math.round(value)));
  const label = cover?.querySelector("[data-loader-value]");
  const bar = cover?.querySelector("[data-loader-bar]");
  if (label) label.textContent = `${percent}%`;
  if (bar) bar.style.width = `${percent}%`;
}

function setCoverReady() {
  if (!cover || cover.classList.contains("is-ready")) return;
  clearTimeout(introTimer);
  disposeIntroCube();
  cover.classList.remove("is-breaking");
  cover.classList.add("is-ready");
  cover.querySelector(".start-screen")?.setAttribute("aria-hidden", "false");
  setLoaderProgress(100);
  sessionStorage.setItem("campus-gigs-intro-seen", "true");
  requestAnimationFrame(() => cover.querySelector(".start-button")?.focus({ preventScroll: true }));
}

function burstIntroFragments() {
  if (!fragmentCanvas || reducedMotionQuery.matches) return;
  const context = fragmentCanvas.getContext("2d");
  if (!context) return;
  const bounds = fragmentCanvas.getBoundingClientRect();
  const pixelRatio = Math.min(window.devicePixelRatio || 1, 2);
  fragmentCanvas.width = Math.round(bounds.width * pixelRatio);
  fragmentCanvas.height = Math.round(bounds.height * pixelRatio);
  context.setTransform(pixelRatio, 0, 0, pixelRatio, 0, 0);

  const fragments = Array.from({ length: 216 }, (_, index) => {
    const x = index % 6 - 2.5;
    const y = Math.floor(index / 6) % 6 - 2.5;
    const z = Math.floor(index / 36) - 2.5;
    const length = Math.hypot(x, y, z) || 1;
    return {
      x: bounds.width / 2 + x * 7 + z * 3,
      y: bounds.height / 2 + y * 7 - z * 3,
      vx: (x / length) * (90 + Math.random() * 230),
      vy: (y / length) * (90 + Math.random() * 230),
      rotation: Math.random() * Math.PI,
      spin: (Math.random() - .5) * 9,
      size: 2 + Math.random() * 4,
      depth: z
    };
  });
  const startedAt = performance.now();

  function drawFragments(now) {
    const progress = Math.min(1, (now - startedAt) / motion.slow);
    context.clearRect(0, 0, bounds.width, bounds.height);
    fragments.forEach(fragment => {
      const ease = 1 - Math.pow(1 - progress, 2);
      const x = fragment.x + fragment.vx * ease;
      const y = fragment.y + fragment.vy * ease;
      const scale = 1 + fragment.depth * progress * .035;
      context.save();
      context.translate(x, y);
      context.rotate(fragment.rotation + fragment.spin * progress);
      context.globalAlpha = 1 - progress;
      context.fillStyle = fragment.depth % 2 ? "#baff29" : "#f6f5ef";
      context.fillRect(-fragment.size * scale / 2, -fragment.size * scale / 2, fragment.size * scale, fragment.size * scale);
      context.restore();
    });
    if (progress < 1 && !document.hidden) fragmentFrame = requestAnimationFrame(drawFragments);
    else context.clearRect(0, 0, bounds.width, bounds.height);
  }

  cancelAnimationFrame(fragmentFrame);
  fragmentFrame = requestAnimationFrame(drawFragments);
}

function startIntro() {
  if (!cover) return;
  setLoaderProgress(18);
  const pageReady = document.readyState === "complete"
    ? Promise.resolve()
    : new Promise(resolve => window.addEventListener("load", resolve, { once: true }));
  const fontsReady = document.fonts ? document.fonts.ready : Promise.resolve();
  const cubeReady = import("./three-intro.js").then(({ createIntroCube }) => {
    if (cover.classList.contains("is-ready") || cover.classList.contains("is-entering")) return;
    introCube = createIntroCube(cover.querySelector(".cube-stage"), cover.querySelector(".cube-three"));
  }).catch(error => {
    console.error("Three.js intro unavailable; using the CSS and canvas fallback.", error);
  });
  Promise.all([pageReady, fontsReady, cubeReady]).then(() => {
    if (cover.classList.contains("is-ready")) return;
    setLoaderProgress(100);
    introTimer = window.setTimeout(() => {
      if (cover.classList.contains("is-ready")) return;
      cover.classList.add("is-breaking");
      if (introCube) {
        introCube.explode().then(setCoverReady);
      } else {
        burstIntroFragments();
        introTimer = window.setTimeout(setCoverReady, motion.slow);
      }
    }, 5200);
  });
}

function dismissCover() {
  if (!cover) return;
  clearTimeout(introTimer);
  cancelAnimationFrame(fragmentFrame);
  disposeIntroCube();
  if (main) main.inert = false;
  if (headerElement) headerElement.inert = false;
  cover.classList.add("is-entering");
  cover.setAttribute("aria-hidden", "true");
  cover.inert = true;
  document.body.classList.remove("experience-open");
}

function enterExperience() {
  if (!cover || cover.classList.contains("is-entering")) return;
  const AudioContextClass = window.AudioContext || window.webkitAudioContext;
  if (!audioContext && AudioContextClass) audioContext = new AudioContextClass();
  document.activeElement?.blur();
  dismissCover();
  document.querySelector(".role-card button")?.focus({ preventScroll: true });
}

if (cover) {
  cover.querySelector(".start-button")?.addEventListener("click", enterExperience);
  cover.querySelector(".skip-intro")?.addEventListener("click", setCoverReady);
  cover.querySelector(".start-brand")?.addEventListener("click", event => {
    event.preventDefault();
    enterExperience();
  });
  cover.querySelectorAll("[data-start-target]").forEach(link => link.addEventListener("click", event => {
    event.preventDefault();
    const target = document.querySelector(link.dataset.startTarget);
    enterExperience();
    window.setTimeout(() => target?.scrollIntoView({ behavior: reducedMotionQuery.matches ? "auto" : "smooth" }), 850);
  }));
  const skipIntro = new URLSearchParams(location.search).has("skipintro");
  const introSeen = sessionStorage.getItem("campus-gigs-intro-seen") === "true";
  if (introSeen) {
    dismissCover();
  } else {
    document.body.classList.add("experience-open");
    if (main) main.inert = true;
    if (headerElement) headerElement.inert = true;
    if (skipIntro || reducedMotionQuery.matches) setCoverReady();
    else startIntro();
  }
}

function openAuth(tab = "login", role = "") {
  lastAuthTrigger = document.activeElement;
  clearTimeout(authFocusTimer);
  setAuthMaximized(false);
  modal.classList.add("open");
  modal.setAttribute("aria-hidden","false");
  switchTab(tab);
  loginForm.elements.role.value = role;
  document.body.style.overflow = "hidden";
  authFocusTimer = window.setTimeout(() => modal.querySelector("input:not([type=hidden])")?.focus(), 300);
}
function closeAuth() {
  clearTimeout(authFocusTimer);
  lastAuthTrigger?.focus({ preventScroll: true });
  lastAuthTrigger = null;
  modal.classList.remove("open");
  modal.setAttribute("aria-hidden","true");
  document.body.style.overflow = "";
  setAuthMaximized(false);
}
function setAuthMaximized(maximized) {
  modal.classList.toggle("maximized", maximized);
  maximizeButton?.setAttribute("aria-pressed", String(maximized));
  maximizeButton?.setAttribute("aria-label", maximized ? "Restore authentication dialog" : "Maximize authentication dialog");
  if (maximizeButton) maximizeButton.title = maximized ? "Restore size" : "Maximize";
}
function switchTab(tab) {
  document.querySelectorAll(".auth-tabs button").forEach(b => b.classList.toggle("active", b.dataset.tab === tab));
  loginForm.hidden = tab !== "login";
  forgotForm.hidden = true;
  signupForm.hidden = tab !== "signup";
  authTabs.hidden = false;
  heading.textContent = tab === "login" ? "Welcome back." : "Join Campus Gigs.";
  if (tab === "login") loginForm.elements.role.value = loginForm.elements.role.value || "";
}

document.querySelectorAll("[data-auth]").forEach(b => b.addEventListener("click", () => openAuth(b.dataset.auth)));
document.querySelectorAll("[data-login-role]").forEach(b => b.addEventListener("click", () => openAuth("login", b.dataset.loginRole)));
document.querySelector(".auth-close")?.addEventListener("click", closeAuth);
document.querySelector(".auth-backdrop")?.addEventListener("click", closeAuth);
maximizeButton?.addEventListener("click", () => setAuthMaximized(!modal.classList.contains("maximized")));
document.querySelectorAll(".auth-tabs button").forEach(b => b.addEventListener("click", () => switchTab(b.dataset.tab)));
/* Forgot password has two modes: EMAIL (reset link) or ADMIN (choose a new password; an admin approves it). */
let forgotMode = "EMAIL";
async function loadForgotMode() {
  try { forgotMode = (await api("/api/password-reset/mode")).mode || "EMAIL"; } catch { forgotMode = "EMAIL"; }
  const approval = forgotMode === "ADMIN";
  forgotForm.querySelector("[data-approval-fields]").hidden = !approval;
  forgotForm.querySelector("[data-forgot-label]").textContent = approval ? "Send to admin for approval" : "Send reset link";
  forgotForm.querySelector("[data-forgot-description]").textContent = approval
    ? "Enter your account email and choose a new password. An administrator will confirm it's really you and approve the change, then you can sign in with the new password."
    : "Enter the email you signed up with and we’ll email you a one-time reset link.";
}
document.querySelector("#forgot-password")?.addEventListener("click", () => {
  loadForgotMode();
  ["newPassword", "confirmNewPassword", "note"].forEach(name => { forgotForm.elements[name].value = ""; });
  forgotForm.elements.email.value = loginForm.elements.email.value;
  loginForm.hidden = true;
  signupForm.hidden = true;
  forgotForm.hidden = false;
  authTabs.hidden = true;
  heading.textContent = "Reset your password.";
  forgotForm.querySelector("[data-error]").textContent = "";
  forgotForm.querySelector("[data-success]").textContent = "";
  forgotForm.elements.email.focus();
});
document.querySelector("[data-back-to-login]")?.addEventListener("click", () => switchTab("login"));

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

forgotForm.addEventListener("submit", async event => {
  event.preventDefault();
  const email = forgotForm.elements.email.value.trim();
  const error = forgotForm.querySelector("[data-error]");
  const success = forgotForm.querySelector("[data-success]");
  error.textContent = "";
  success.textContent = "";
  if (!validEmail(email)) {
    error.textContent = "Enter a valid email address";
    return;
  }
  const approval = forgotMode === "ADMIN";
  const password = forgotForm.elements.newPassword.value;
  if (approval) {
    if (password.length < 8) { error.textContent = "Use a password with at least 8 characters"; return; }
    if (password !== forgotForm.elements.confirmNewPassword.value) { error.textContent = "The two passwords don't match"; return; }
  }
  const submit = forgotForm.querySelector(".auth-submit");
  submit.disabled = true;
  try {
    const result = approval
      ? await api("/api/password-reset/request-approval", {
          method: "POST",
          body: JSON.stringify({ email, password, note: forgotForm.elements.note.value.trim() })
        })
      : await api("/api/password-reset/request", { method: "POST", body: JSON.stringify({ email }) });
    success.textContent = result.message;
    if (approval) {
      forgotForm.elements.newPassword.value = "";
      forgotForm.elements.confirmNewPassword.value = "";
    } else {
      forgotForm.querySelector("[data-forgot-label]").textContent = "Send again";
    }
  } catch (ex) {
    error.textContent = ex.message;
  } finally {
    submit.disabled = false;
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
  delete data.confirmPassword;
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
  ADMINISTRATOR:["admin@campusgigs.local","Admin@123"]
};
document.querySelectorAll("[data-demo]").forEach(b => b.addEventListener("click", () => {
  switchTab("login");
  loginForm.elements.email.value = demos[b.dataset.demo][0];
  loginForm.elements.password.value = demos[b.dataset.demo][1];
  validateLogin();
}));

document.addEventListener("keydown", event => {
  if (cover && !cover.classList.contains("is-entering")) {
    if (event.key === "Escape") {
      setCoverReady();
      return;
    }
    if (event.key === "Enter" && document.activeElement === document.body && cover.classList.contains("is-ready")) {
      enterExperience();
      return;
    }
    if (event.key === "Tab") {
      const focusable = [...cover.querySelectorAll('a[href],button:not([disabled])')]
        .filter(element => element.getClientRects().length && getComputedStyle(element).visibility !== "hidden");
      const first = focusable[0];
      const last = focusable[focusable.length - 1];
      if (!first) {
        event.preventDefault();
      } else if (event.shiftKey && (document.activeElement === first || !cover.contains(document.activeElement))) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && (document.activeElement === last || !cover.contains(document.activeElement))) {
        event.preventDefault();
        first.focus();
      }
    }
    return;
  }
  if (event.key === "Escape") {
    closeAuth();
    closeStory();
    if (mobileMenu?.classList.contains("open")) {
      mobileMenu.classList.remove("open");
      mobileMenu.setAttribute("aria-hidden", "true");
      menu?.setAttribute("aria-expanded", "false");
    }
  }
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
const roleSection = document.querySelector(".role-story");
const storyViewport = document.querySelector(".story-viewport");
const storyTrack = document.querySelector(".story-strip");
const desktopNav = document.querySelector(".desktop-nav");
const navLinks = [...(desktopNav?.querySelectorAll("a") || [])];
let horizontalTravel = 0;
let scrollFrame = 0;

function moveNavIndicator(link) {
  if (!desktopNav || !link) return;
  const navBounds = desktopNav.getBoundingClientRect();
  const linkBounds = link.getBoundingClientRect();
  desktopNav.style.setProperty("--nav-indicator-x", `${linkBounds.left - navBounds.left}px`);
  desktopNav.style.setProperty("--nav-indicator-width", `${linkBounds.width}px`);
}

desktopNav?.addEventListener("click", event => {
  const link = event.target.closest("a");
  if (link) moveNavIndicator(link);
});

document.querySelectorAll(
  ".hero-copy,.role-card,.section-label,.story-strip article,.timeline-heading,.timeline article," +
  ".feature-grid article,.escrow-copy,.escrow-stage,.stats-grid article,.faq-grid,footer>*"
).forEach((element, index) => {
  element.setAttribute("data-reveal", "");
  if (element.matches(".role-card,.feature-grid article,.timeline article")) {
    element.style.setProperty("--reveal-delay", `${(index % 6) * 70}ms`);
  }
});

function measureStory() {
  if (!roleSection || !storyViewport || !storyTrack || !document.body.classList.contains("scroll-motion-enabled")) {
    horizontalTravel = 0;
    roleSection?.style.removeProperty("--story-section-height");
    if (storyTrack) storyTrack.style.transform = "";
    return;
  }
  horizontalTravel = Math.max(0, storyTrack.scrollWidth - storyViewport.clientWidth);
  roleSection.style.setProperty("--story-section-height", `${innerHeight + horizontalTravel}px`);
}

function updateMotionMode() {
  const enabled = !reducedMotionQuery.matches;
  document.body.classList.toggle("motion-ready", enabled);
  document.body.classList.toggle("scroll-motion-enabled", enabled && innerWidth > 760);
  if (!enabled) document.querySelectorAll("[data-reveal]").forEach(element => element.classList.add("visible"));
  measureStory();
}

updateMotionMode();

const revealObserver = "IntersectionObserver" in window
  ? new IntersectionObserver(entries => entries.forEach(entry => {
    if (!entry.isIntersecting) return;
    entry.target.classList.add("visible");
    revealObserver.unobserve(entry.target);
  }), { threshold: .12, rootMargin: "0px 0px -6% 0px" })
  : null;
document.querySelectorAll("[data-reveal]").forEach(element => {
  if (reducedMotionQuery.matches || !revealObserver) element.classList.add("visible");
  else revealObserver.observe(element);
});

/* Role cards: the card nearest the centre is "in focus" (bigger, brighter, list pops in);
   the outlined watermark word and glows drift with the horizontal scroll. */
const storyCards = [...document.querySelectorAll(".story-strip article")];
const storyDots = [...document.querySelectorAll(".story-progress i")];
function updateStoryFocus() {
  if (!storyCards.length) return;
  const motion = document.body.classList.contains("scroll-motion-enabled");
  const view = storyViewport?.getBoundingClientRect() || { left: 0, width: innerWidth };
  const centre = view.left + view.width / 2;
  let best = 0, bestFocus = -1;
  storyCards.forEach((card, index) => {
    const rect = card.getBoundingClientRect();
    const dx = rect.left + rect.width / 2 - centre;
    const focus = motion ? Math.max(0, 1 - Math.abs(dx) / (view.width * .8)) : 1;
    card.style.setProperty("--focus", focus.toFixed(3));
    card.style.setProperty("--shift", (motion ? dx * -.14 : 0).toFixed(1));
    card.style.setProperty("--dir", dx < 0 ? "-1" : "1");
    card.classList.toggle("is-focus", !motion || focus > .55);
    if (focus > bestFocus) { bestFocus = focus; best = index; }
  });
  storyDots.forEach((dot, index) => dot.classList.toggle("active", index === best));
}
storyCards.forEach(card => {
  card.addEventListener("pointermove", event => {
    if (reducedMotionQuery.matches || event.pointerType === "touch") return;
    const rect = card.getBoundingClientRect();
    card.style.setProperty("--rx", `${((event.clientY - rect.top) / rect.height - .5) * -6}deg`);
    card.style.setProperty("--ry", `${((event.clientX - rect.left) / rect.width - .5) * 8}deg`);
    card.style.setProperty("--gx", `${(event.clientX - rect.left) / rect.width * 100}%`);
    card.style.setProperty("--gy", `${(event.clientY - rect.top) / rect.height * 100}%`);
  });
  card.addEventListener("pointerleave", () => {
    card.style.setProperty("--rx", "0deg");
    card.style.setProperty("--ry", "0deg");
  });
});
const aboutSection = document.querySelector(".about");
aboutSection?.addEventListener("pointermove", event => {
  if (reducedMotionQuery.matches) return;
  const rect = aboutSection.getBoundingClientRect();
  aboutSection.style.setProperty("--mx", `${(event.clientX - rect.left) / rect.width * 100}%`);
  aboutSection.style.setProperty("--my", `${(event.clientY - rect.top) / rect.height * 100}%`);
});
updateStoryFocus();

function onScroll() {
  if (scrollFrame) return;
  scrollFrame = requestAnimationFrame(() => {
    scrollFrame = 0;
    const max = document.documentElement.scrollHeight - innerHeight;
    if (progress) progress.style.width = `${max > 0 ? scrollY / max * 100 : 0}%`;
    headerElement?.classList.toggle("scrolled", scrollY > 30);

    // Highlight the last section whose top has scrolled past the header, so sections without
    // their own link (escrow, stats) keep the previous link lit instead of jumping back to Intro.
    let current = navLinks[0];
    navLinks.forEach(link => {
      const target = document.querySelector(link.getAttribute("href"));
      if (target && target.getBoundingClientRect().top <= 160) current = link;
    });
    // At the very bottom the last section (Q/A) may never reach the header line.
    if (max > 0 && scrollY >= max - 4) current = navLinks[navLinks.length - 1];
    navLinks.forEach(link => link.classList.toggle("active", link === current));
    moveNavIndicator(current);

    const activeSection = [...document.querySelectorAll("[data-section]")].find(section => {
      const rect = section.getBoundingClientRect();
      return rect.top <= innerHeight * .42 && rect.bottom > innerHeight * .42;
    });
    if (activeSection && !document.body.dataset.activeRole) {
      document.body.dataset.atmosphere = activeSection.dataset.section;
    }

    if (horizontalTravel && roleSection && storyTrack) {
      const sectionTop = roleSection.getBoundingClientRect().top;
      const amount = Math.max(0, Math.min(1, -sectionTop / horizontalTravel));
      storyTrack.style.transform = `translate3d(${-horizontalTravel * amount}px,0,0)`;
    }
    updateStoryFocus();

    const timeline = document.querySelector(".timeline");
    const timelineLine = document.querySelector(".timeline-line span");
    if (timeline && timelineLine) {
      const rect = timeline.getBoundingClientRect();
      const amount = reducedMotionQuery.matches
        ? 1
        : Math.max(0, Math.min(1, (innerHeight * .65 - rect.top) / rect.height));
      timelineLine.style.height = `${amount * 100}%`;
      timeline.querySelectorAll("article").forEach(article => {
        article.classList.toggle("active", reducedMotionQuery.matches || article.getBoundingClientRect().top < innerHeight * .68);
      });
    }

    if (!reducedMotionQuery.matches) {
      document.querySelectorAll(".hero-orbit").forEach((orbit, index) => {
        orbit.style.transform = `translate3d(0,${scrollY * (index ? -.045 : .075)}px,0)`;
      });
    }
  });
}
addEventListener("scroll", onScroll, { passive: true });
addEventListener("resize", () => { updateMotionMode(); onScroll(); }, { passive: true });
reducedMotionQuery.addEventListener?.("change", () => { updateMotionMode(); onScroll(); });
onScroll();

document.querySelectorAll(".role-card").forEach(card => {
  const setRoleAtmosphere = () => {
    document.body.dataset.activeRole = card.dataset.roleCard;
  };
  const clearRoleAtmosphere = () => {
    if (card.matches(":focus-within")) return;
    delete document.body.dataset.activeRole;
    card.style.setProperty("--tilt-x", "0deg");
    card.style.setProperty("--tilt-y", "0deg");
  };
  card.addEventListener("pointermove", event => {
    if (event.pointerType !== "mouse" || reducedMotionQuery.matches) return;
    const rect = card.getBoundingClientRect();
    const x = (event.clientX - rect.left) / rect.width - .5;
    const y = (event.clientY - rect.top) / rect.height - .5;
    card.style.setProperty("--tilt-x", `${-y * 10}deg`);
    card.style.setProperty("--tilt-y", `${x * 12}deg`);
    setRoleAtmosphere();
  });
  card.addEventListener("pointerleave", clearRoleAtmosphere);
  card.addEventListener("focusin", setRoleAtmosphere);
  card.addEventListener("focusout", () => {
    window.setTimeout(clearRoleAtmosphere, 0);
  });
});

const countObserver = new IntersectionObserver(entries => entries.forEach(entry => {
  if (!entry.isIntersecting) return;
  const el = entry.target;
  const target = Number(el.dataset.count);
  if (reducedMotionQuery.matches) {
    el.textContent = target.toLocaleString();
    countObserver.unobserve(el);
    return;
  }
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

const story = document.querySelector(".story-panel");
let lastStoryTrigger = null;
function closeStory() {
  if (!story?.classList.contains("open")) return;
  story?.classList.remove("open");
  story?.setAttribute("aria-hidden", "true");
  lastStoryTrigger?.focus({ preventScroll: true });
}
const stories = {
  "Escrow protection":"Rewards are locked by the client when a gig is posted. The amount remains reserved until approval or an administrator resolution.",
  "Skill filtering":"Freelancers browse by skill, reward and deadline. Clients receive applications that match the work they need.",
  "Dispute resolution":"A dispute freezes the held escrow. Administrators can release it, refund it or split it with a live allocation.",
  "Transaction ledger":"Each lock, release, refund and payout is recorded as an append-only ledger event for accountability.",
  "Offline snapshots":"Administrators can export activity snapshots and safely restore them when needed.",
  "Secure accounts":"Authentication uses server-held sessions. The backend role guard decides which dashboard and actions are allowed."
};
document.querySelectorAll("[data-story]").forEach(b => b.addEventListener("click", () => {
  lastStoryTrigger = b;
  story.querySelector("h2").textContent = b.dataset.story;
  story.querySelector(".story-body").textContent = stories[b.dataset.story];
  story.classList.add("open");
  story.setAttribute("aria-hidden","false");
  story.querySelector(".story-close")?.focus({ preventScroll: true });
}));
document.querySelector(".story-close")?.addEventListener("click", closeStory);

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
mobileMenu?.querySelectorAll("a").forEach(a => a.addEventListener("click",()=>{
  mobileMenu.classList.remove("open");
  mobileMenu.setAttribute("aria-hidden","true");
  menu?.setAttribute("aria-expanded","false");
}));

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
  let heroFrame = 0;
  function draw(t) {
    heroFrame = 0;
    if (document.hidden || !ctx) return;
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
    heroFrame = requestAnimationFrame(draw);
  }
  function startHeroMotion() {
    if (!reducedMotionQuery.matches && !document.hidden && !heroFrame) heroFrame = requestAnimationFrame(draw);
  }
  document.addEventListener("visibilitychange", () => {
    if (document.hidden) {
      cancelAnimationFrame(heroFrame);
      heroFrame = 0;
    } else startHeroMotion();
  });
  startHeroMotion();
}
