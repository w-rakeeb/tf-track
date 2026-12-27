"use strict";

// Preview switches only change this page. No app storage or live API is used.
for (const group of document.querySelectorAll(".switch")) {
  const chapter = group.closest(".chapter");
  const controls = Array.from(group.querySelectorAll("button"));
  function select(button) {
    for (const control of controls) control.setAttribute("aria-pressed", String(control === button));
    chapter.dataset.scene = button.dataset.view;
    for (const example of chapter.querySelectorAll("[data-example]")) {
      example.setAttribute("aria-hidden", String(example.dataset.example !== chapter.dataset.scene));
    }
  }
  select(controls[0]);
  group.addEventListener("click", (event) => {
    const button = event.target.closest("button");
    if (button) select(button);
  });
  group.addEventListener("keydown", (event) => {
    if (!["ArrowLeft", "ArrowRight"].includes(event.key)) return;
    event.preventDefault();
    const direction = event.key === "ArrowLeft" ? -1 : 1;
    const index = (controls.indexOf(event.target) + direction + controls.length) % controls.length;
    controls[index].focus();
    select(controls[index]);
  });
  group.hidden = false;
  group.classList.add("ready");
}

// Leave all content visible with scripting disabled or reduced motion enabled.
if ("IntersectionObserver" in window && matchMedia("(prefers-reduced-motion: no-preference)").matches) {
  const entrance = new IntersectionObserver((entries) => {
    for (const entry of entries) {
      if (!entry.isIntersecting) continue;
      entry.target.classList.add("in-view");
      entrance.unobserve(entry.target);
    }
  }, { threshold: 0.08 });
  for (const panel of document.querySelectorAll(".chapter, .end")) entrance.observe(panel);
}
