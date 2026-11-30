const reducedMotion = matchMedia("(prefers-reduced-motion: reduce)");

const toggleAll = (selector, className, on) =>
  document.querySelectorAll(selector).forEach(element => element.classList.toggle(className, on));

const brake = () => {
  toggleAll(".brake", "on", true);
  setTimeout(() => toggleAll(".hazard", "blinking", true), 900);
  setTimeout(() => {
    toggleAll(".hazard", "blinking", false);
    toggleAll(".brake", "on", false);
    setTimeout(brake, 8000 + Math.random() * 14000);
  }, 3000);
};

if (!reducedMotion.matches) setTimeout(brake, 1600);
