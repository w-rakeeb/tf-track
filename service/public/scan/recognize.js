"use strict";

// Dedicated worker. Only bundled model and engine files are fetched. Images are in memory.
async function init(bundle) {
  if (typeof TesseractCore === "undefined") importScripts("tesseract-core-lstm.js");
  const options = { TesseractProgress: () => {} };
  if (bundle) options.wasmBinary = new Uint8Array(bundle.wasm);
  const [t, lang] = await Promise.all([
    TesseractCore(options),
    bundle
      ? bundle.model
      : fetch("eng.traineddata").then((r) => {
          if (!r.ok) throw Error();
          return r.arrayBuffer();
        }),
  ]);
  t.FS.writeFile("/eng.traineddata", new Uint8Array(lang));
  const api = new t.TessBaseAPI();
  t.FS.writeFile("/config", "user_defined_dpi 240\n");
  if (api.Init(null, "eng", 1, "/config") !== 0) throw Error("Model not ready");
  api.SetVariable("preserve_interword_spaces", "1");
  return { t, api };
}
let ready;
function linesOf(text) {
  const lines = [];
  for (const item of text.split("\n")) {
    const parts = item.split("\t");
    if (parts[0] !== "5" || !parts[11]?.trim()) continue;
    const [x, y, w, h, conf] = parts.slice(6, 11).map(Number),
      word = parts[11].trim();
    let prev = lines[lines.length - 1];
    if (
      prev &&
      Math.min(prev.y + prev.h, y + h) - Math.max(prev.y, y) > Math.min(prev.h, h) * 0.4 &&
      x >= prev.x &&
      x - prev.right < Math.max(h, prev.h) * 1.25
    ) {
      prev.value += " " + word;
      prev.right = x + w;
      prev.conf = Math.min(conf, prev.conf);
    } else lines.push({ x, y, h, right: x + w, conf, value: word });
  }
  return lines;
}
self.onmessage = async (e) => {
  try {
    if (!ready) ready = init(e.data.bundle);
    const { t, api } = await ready;
    const results = [];
    for (const image of e.data.images) {
      t.FS.writeFile("/input", new Uint8Array(image));
      try {
        if (api.SetImageFile(1, 0)) continue;
        api.SetVariable("tessedit_pageseg_mode", "6");
        api.Recognize(null);
        const first = linesOf(api.GetTSVText(0));
        results.push(first);
        if (first.length !== 2) {
          api.SetVariable("tessedit_pageseg_mode", "11");
          api.Recognize(null);
          results.push(linesOf(api.GetTSVText(0)));
        }
      } finally {
        t.FS.unlink("/input");
        api.Clear();
      }
    }
    self.postMessage({ results, id: e.data.id });
  } catch {
    self.postMessage({
      id: e.data.id,
      error: "Recognition unavailable. Try again or enter the names manually.",
    });
  }
};
