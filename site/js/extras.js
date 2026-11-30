const grid = document.querySelector(".extras-grid");
const reducedMotion = matchMedia("(prefers-reduced-motion: reduce)");

const riseWhenInView = () => {
  const items = [...grid.querySelectorAll(".extras-item")];
  items.forEach(item => item.classList.add("is-waiting"));

  const observer = new IntersectionObserver(([entry]) => {
    if (!entry.isIntersecting) return;
    items.forEach(item => item.classList.remove("is-waiting"));
    observer.disconnect();
  }, { rootMargin: "0px 0px -30% 0px" });

  observer.observe(grid);
};

if (grid && !reducedMotion.matches && "IntersectionObserver" in window) riseWhenInView();
