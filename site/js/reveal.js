const reducedMotion = matchMedia("(prefers-reduced-motion: reduce)").matches;
const targets = document.querySelectorAll("[data-reveal]");

const reveal = () => {
  const observer = new IntersectionObserver(entries => {
    entries.forEach(entry => {
      if (!entry.isIntersecting) return;
      entry.target.classList.add("is-visible");
      observer.unobserve(entry.target);
    });
  }, { rootMargin: "0px 0px -10% 0px" });
  targets.forEach(target => observer.observe(target));
  document.documentElement.classList.add("reveal-ready");
};

if (!reducedMotion && "IntersectionObserver" in window) reveal();
