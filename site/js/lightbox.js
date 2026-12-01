import PhotoSwipeLightbox from "./vendor/photoswipe/photoswipe-lightbox.esm.min.js";

const pt = document.documentElement.lang.startsWith("pt");
const wide = window.matchMedia("(min-width: 64em)");
const medium = window.matchMedia("(min-width: 40em)");
const TOP_BAR = 4;
const CAPTION_GAP = 20;

const rem = () => parseFloat(getComputedStyle(document.documentElement).fontSize) || 16;

function padding() {
  const unit = rem();
  const top = (TOP_BAR + 1) * unit;
  if (wide.matches) return { top, bottom: 4.5 * unit, left: 1.5 * unit, right: 10 * unit };
  const thumb = medium.matches ? 7 : 5.5;
  return { top, bottom: (thumb + 2 + 3.5) * unit, left: unit, right: unit };
}

function registerThumbs(pswp, items) {
  pswp.ui.registerElement({
    name: "thumbs",
    appendTo: "root",
    tagName: "div",
    onInit: element => {
      element.className = "gallery-thumbs";
      const buttons = items.map((item, index) => {
        const button = document.createElement("button");
        const image = document.createElement("img");
        button.type = "button";
        button.className = "gallery-thumb";
        button.setAttribute("aria-label", `${pt ? "Ver imagem" : "Show image"} ${index + 1}: ${item.alt}`);
        image.src = item.src;
        image.alt = "";
        button.append(image);
        button.addEventListener("click", () => pswp.goTo(index));
        element.append(button);
        return button;
      });

      pswp.on("change", () => {
        buttons.forEach((button, index) => button.setAttribute("aria-pressed", String(index === pswp.currIndex)));
        const box = element.getBoundingClientRect();
        const item = buttons[pswp.currIndex].getBoundingClientRect();
        element.scrollBy({
          left: item.left + item.width / 2 - (box.left + box.width / 2),
          top: item.top + item.height / 2 - (box.top + box.height / 2),
          behavior: "instant"
        });
      });
    }
  });
}

function registerCaption(pswp) {
  pswp.ui.registerElement({
    name: "caption",
    appendTo: "root",
    tagName: "p",
    onInit: element => {
      element.className = "gallery-caption";
      element.setAttribute("aria-live", "polite");

      function place() {
        const slide = pswp.currSlide;
        if (!slide || !slide.zoomLevels) return;
        const pad = padding();
        const area = pswp.viewportSize.y - pad.top - pad.bottom;
        const height = slide.height * slide.zoomLevels.initial;
        element.textContent = slide.data.alt;
        element.style.left = `${pad.left}px`;
        element.style.right = `${pad.right}px`;
        element.style.top = `${pad.top + (area + height) / 2 + CAPTION_GAP}px`;
        element.hidden = slide.currZoomLevel > slide.zoomLevels.initial + 0.01;
      }

      pswp.on("change", place);
      pswp.on("resize", place);
      pswp.on("afterInit", place);
      pswp.on("zoomPanUpdate", place);
    }
  });
}

function setupGallery(selector) {
  const images = [...document.querySelectorAll(selector)];
  if (!images.length) return;

  const items = images.map(image => ({
    src: image.getAttribute("src"),
    width: Number(image.getAttribute("width")),
    height: Number(image.getAttribute("height")),
    alt: image.alt,
    element: image
  }));

  const lightbox = new PhotoSwipeLightbox({
    dataSource: items,
    pswpModule: () => import("./vendor/photoswipe/photoswipe.esm.min.js"),
    paddingFn: padding,
    bgOpacity: 1,
    secondaryZoomLevel: 2,
    maxZoomLevel: 4,
    showHideAnimationType: "zoom",
    indexIndicatorSep: " / ",
    closeTitle: pt ? "Fechar" : "Close",
    closeSVG: '<svg class="gallery-close" viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>',
    zoomTitle: pt ? "Ampliar" : "Zoom",
    arrowPrevTitle: pt ? "Anterior" : "Previous",
    arrowNextTitle: pt ? "Próxima" : "Next"
  });

  lightbox.on("uiRegister", () => {
    registerThumbs(lightbox.pswp, items);
    registerCaption(lightbox.pswp);
  });
  lightbox.init();

  images.forEach((image, index) => {
    image.style.cursor = "zoom-in";
    image.tabIndex = 0;
    image.setAttribute("role", "button");
    const open = () => lightbox.loadAndOpen(index);
    image.addEventListener("click", open);
    image.addEventListener("keydown", event => {
      if (event.key === "Enter" || event.key === " ") { event.preventDefault(); open(); }
    });
  });
}

setupGallery(".moment-shot");
setupGallery(".car-frame-bezel img");
setupGallery(".phone-frame-screen img");
