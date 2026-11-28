import { api } from "../model/api.js";

const form = document.querySelector("#login-form");
form?.addEventListener("submit", async event => {
  event.preventEvent ? event.preventEvent() : event.preventDefault();
  const data = Object.fromEntries(new FormData(form));
  const error = form.querySelector("[data-error]");
  try {
    const session = await api("/api/login", {
      method: "POST",
      body: JSON.stringify(data)
    });
    window.location.assign(session.dashboard);
  } catch (ex) {
    error.textContent = ex.message;
  }
});
