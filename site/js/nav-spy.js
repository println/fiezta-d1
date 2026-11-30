const links = new Map([...document.querySelectorAll(".nav-links a")].map(link => [link.hash.slice(1), link]));

const markCurrent = id => links.forEach((link, key) => link.toggleAttribute("aria-current", key === id));

const observer = new IntersectionObserver(entries => {
  entries.filter(entry => entry.isIntersecting).forEach(entry => markCurrent(entry.target.id));
}, { rootMargin: "-45% 0px -50% 0px" });

links.forEach((_, id) => {
  const section = document.getElementById(id);
  if (section) observer.observe(section);
});

const navLogo = document.querySelector(".nav-logo");
const heroLogo = document.querySelector(".hero-logo");

if (navLogo && heroLogo) {
  const navHeight = document.querySelector(".nav").offsetHeight;
  new IntersectionObserver(([entry]) => navLogo.classList.toggle("is-muted", entry.isIntersecting), {
    rootMargin: `-${navHeight}px 0px 0px 0px`
  }).observe(heroLogo);
}
