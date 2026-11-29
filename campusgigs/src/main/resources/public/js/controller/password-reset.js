import { api } from "../model/api.js";

const form = document.querySelector("#reset-password-form");
const token = new URLSearchParams(location.search).get("token") || "";
const submit = form.querySelector(".auth-submit");
const error = form.querySelector("[data-error]");
const success = form.querySelector("[data-success]");
const password = form.elements.password;
const confirmation = form.elements.confirmPassword;

function validate() {
  const message = password.value.length < 8
    ? "Use a password with at least 8 characters"
    : confirmation.value !== password.value
      ? "Passwords do not match"
      : "";
  error.textContent = message;
  submit.disabled = !token || !!message;
  return !submit.disabled;
}

if (!token) {
  error.textContent = "This password reset link is invalid or expired.";
  password.disabled = true;
  confirmation.disabled = true;
  submit.disabled = true;
}

form.addEventListener("input", validate);
form.addEventListener("submit", async event => {
  event.preventDefault();
  if (!validate()) return;
  error.textContent = "";
  submit.disabled = true;
  try {
    await api("/api/password-reset/confirm", {
      method: "POST",
      body: JSON.stringify({ token, password: password.value })
    });
    success.textContent = "Your password has been reset. You can now sign in.";
    password.disabled = true;
    confirmation.disabled = true;
    window.history.replaceState(null, "", window.location.pathname);
  } catch (ex) {
    error.textContent = ex.message;
    submit.disabled = false;
  }
});
