const reducedMotion = matchMedia("(prefers-reduced-motion: reduce)");

export const createRotator = ({ picker, watched, buttons, onSelect, interval = 3000, showProgress = false }) => {
  let current = 0;
  let timer = 0;
  let inView = false;
  let hovered = false;
  let stopped = reducedMotion.matches;

  if (showProgress) picker.style.setProperty("--autoplay", `${interval}ms`);

  const select = index => {
    current = index;
    onSelect(index);
    buttons.forEach((button, position) => button.setAttribute("aria-pressed", position === index));
  };

  const pause = () => {
    clearTimeout(timer);
    picker.classList.remove("is-autoplaying");
  };

  const play = () => {
    pause();
    if (stopped || !inView || hovered) return;
    picker.classList.toggle("is-autoplaying", showProgress);
    timer = setTimeout(() => {
      select((current + 1) % buttons.length);
      play();
    }, interval);
  };

  buttons.forEach((button, index) => {
    button.addEventListener("click", () => {
      stopped = true;
      pause();
      select(index);
    });
    picker.append(button);
  });

  const hold = on => () => { hovered = on; play(); };
  [picker, watched].forEach(element => {
    element.addEventListener("mouseenter", hold(true));
    element.addEventListener("mouseleave", hold(false));
  });
  picker.addEventListener("focusin", hold(true));
  picker.addEventListener("focusout", hold(false));

  new IntersectionObserver(([entry]) => {
    inView = entry.isIntersecting;
    play();
  }, { threshold: 0.4 }).observe(watched);

  select(0);
};

export const createButton = (className, { text = "", label = "" } = {}) => {
  const button = document.createElement("button");
  button.type = "button";
  button.className = className;
  button.textContent = text;
  if (label) button.setAttribute("aria-label", label);
  return button;
};
