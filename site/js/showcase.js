import { createRotator, createButton } from "./rotator.js";

const stage = document.querySelector(".showcase-stage");

const buildPicker = () => {
  const frames = [...stage.querySelectorAll(".car-frame")];
  const picker = document.createElement("div");
  picker.className = "chip-list showcase-picker";
  picker.setAttribute("role", "group");
  picker.setAttribute("aria-label", stage.dataset.pickLabel);

  createRotator({
    picker,
    watched: stage,
    buttons: frames.map(frame => createButton("chip chip-button", { text: frame.querySelector("figcaption").textContent })),
    onSelect: index => frames.forEach((frame, position) => frame.classList.toggle("is-active", position === index)),
    showProgress: true
  });

  stage.before(picker);
  stage.classList.add("is-interactive");
};

if (stage) buildPicker();
