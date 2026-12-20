"use strict";

// Roda dentro da página (content script registrado com a identidade do perfil)
function injected(ID) {
  const w = window.wrappedJSObject;
  const E = (fn) => exportFunction(fn, window);

  function getter(proto, name, fn) {
    try {
      const d = new w.Object();
      d.get = E(fn);
      d.configurable = true;
      d.enumerable = true;
      w.Object.defineProperty(proto, name, d);
    } catch (e) {}
  }

  // Tela
  getter(w.Screen.prototype, "width", () => ID.screenW);
  getter(w.Screen.prototype, "height", () => ID.screenH);
  getter(w.Screen.prototype, "availWidth", () => ID.screenW);
  getter(w.Screen.prototype, "availHeight", () => ID.screenH);
  getter(w, "devicePixelRatio", () => ID.dpr);

  // WebGL (vendor e renderer "unmasked")
  const vendor = ID.glVendor;
  const renderer = ID.glRenderer.indexOf("Mali") === 0
    ? ID.glRenderer + ", or similar" : ID.glRenderer;
  function patchGL(Ctor) {
    if (!Ctor) return;
    const proto = Ctor.prototype;
    const orig = proto.getParameter;
    proto.getParameter = E(function (p) {
      if (p === 37445) return vendor;
      if (p === 37446) return renderer;
      return orig.call(this, p);
    });
  }
  patchGL(w.WebGLRenderingContext);
  patchGL(w.WebGL2RenderingContext);

  // Canvas: ruído estável por perfil
  const seed = ID.canvasSeed >>> 0;
  function addNoise(data) {
    let x = seed || 1;
    for (let i = 0; i < data.length; i += 4) {
      x = (x ^ (x << 13)) >>> 0;
      x = (x ^ (x >>> 17)) >>> 0;
      x = (x ^ (x << 5)) >>> 0;
      if ((x & 7) === 0) data[i + ((x >>> 3) % 3)] ^= 1;
    }
  }

  const CP = w.CanvasRenderingContext2D.prototype;
  const HP = w.HTMLCanvasElement.prototype;
  const origGetImageData = CP.getImageData;
  const origToDataURL = HP.toDataURL;
  const origToBlob = HP.toBlob;

  function noisyCopy(canvas) {
    try {
      const wd = canvas.width, ht = canvas.height;
      if (!wd || !ht || wd * ht > 4000000) return null;
      const c = w.document.createElement("canvas");
      c.width = wd;
      c.height = ht;
      const ctx = c.getContext("2d");
      ctx.drawImage(canvas, 0, 0);
      const img = origGetImageData.call(ctx, 0, 0, wd, ht);
      addNoise(img.data);
      ctx.putImageData(img, 0, 0);
      return c;
    } catch (e) { return null; }
  }

  CP.getImageData = E(function (sx, sy, sw, sh) {
    const img = origGetImageData.call(this, sx, sy, sw, sh);
    try { addNoise(img.data); } catch (e) {}
    return img;
  });
  HP.toDataURL = E(function () {
    const c = noisyCopy(this);
    return origToDataURL.apply(c || this, arguments);
  });
  HP.toBlob = E(function () {
    const c = noisyCopy(this);
    return origToBlob.apply(c || this, arguments);
  });
}

async function init() {
  for (let i = 0; i < 40; i++) {
    try {
      const r = await browser.runtime.sendNativeMessage("browser", { type: "identity" });
      if (!r) return; // RFP ligado ou sem identidade: não faz nada
      const id = typeof r === "string" ? JSON.parse(r) : r;
      await browser.contentScripts.register({
        matches: ["<all_urls>"],
        allFrames: true,
        matchAboutBlank: true,
        runAt: "document_start",
        js: [{ code: "(" + injected.toString() + ")(" + JSON.stringify(id) + ");" }]
      });
      return;
    } catch (e) {
      await new Promise((res) => setTimeout(res, 250));
    }
  }
}
init();
