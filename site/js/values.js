import PhotoSwipeLightbox from "./vendor/photoswipe/photoswipe-lightbox.esm.min.js";

const openers = [...document.querySelectorAll(".values-open[data-value]")];
const pt = document.documentElement.lang.startsWith("pt");
const lang = pt ? "pt" : "en";

const escape = text => text.replace(/[&<>"]/g, char => `&#${char.charCodeAt(0)};`);

const slideHtml = (value, index, logo) => `
  <section class="values-slide">
    <p class="values-number">#${String(index + 1).padStart(2, "0")}</p>
    <div class="values-body">
      <p class="values-watermark" aria-hidden="true">${pt ? "VALORES" : "VALUES"}</p>
      <h3 class="values-title">${escape(value.title[lang])}</h3>
      <div class="values-bar"></div>
      <p class="values-text">${escape(value.text[lang])}</p>
    </div>
    <img class="values-logo" src="${logo}" alt="Fiezta" width="1800" height="650">
  </section>`;

if (openers.length) {
  const values = await fetch(new URL("../data/values.json", import.meta.url)).then(response => response.json());

  const lightbox = new PhotoSwipeLightbox({
    dataSource: values,
    pswpModule: () => import("./vendor/photoswipe/photoswipe.esm.min.js"),
    mainClass: "pswp--values",
    bgOpacity: 1,
    showHideAnimationType: "fade",
    indexIndicatorSep: " / ",
    zoom: false,
    closeTitle: pt ? "Fechar" : "Close",
    closeSVG: '<svg class="values-close" viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>',
    arrowPrevTitle: pt ? "Anterior" : "Previous",
    arrowNextTitle: pt ? "Próximo" : "Next"
  });
  lightbox.addFilter("itemData", (value, index) => ({
    html: slideHtml(value, index, document.querySelector(".nav-logo img").src)
  }));
  lightbox.init();

  for (const opener of openers) {
    const index = Math.max(values.findIndex(value => value.id === opener.dataset.value), 0);
    opener.addEventListener("click", () => lightbox.loadAndOpen(index));
  }
}
