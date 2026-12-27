"use strict";

// Shared UI between the standalone Android scanner and the web editor.
function discordPair(passes) {
  const candidates = [],
    alternates = new Set();
  // Discord puts the speaker button on the first line and optional profile
  // text after the handle on the second. OCR often sees the dot as * or +.
  const display = (s) => s.trim().replace(/^[|>»]+\s+/, "").replace(/\s+(?:©|®|🔊|🔈|🔉|◉|ⓘ|\(\(\)\))$/u, "").trim();
  const separator = /\s*[•·|«»●∙◦▪]\s*|\s+[-–—:*+<>]\s+|\s+(?=(?:he|she|they|it|him|her|them)\s*\/)/i;
  const user = (s) => s.trim().replace(/^@\s*/, "").replace(/\s*([._])\s*/g, "$1").toLowerCase();
  const valid = (s) => /^[a-z0-9._]{2,32}$/.test(s) && !s.includes("..");
  const ignored =
    /^(discord|about me|note|member since|send message|add friend|message|profile|roles|online|offline|friends|mutual servers|mutual friends|more|activity|edit profile|invite|user profile|connections)$/i;
  for (const [pass, lines] of passes.entries()) {
    for (const l of lines) {
      const raw = display(l.value);
      const handle = raw.split(separator)[0];
      if (raw.length > 1 && !ignored.test(raw))
        alternates.add(handle !== raw && valid(user(handle)) ? user(handle) : raw);
    }
    for (const top of lines) {
      const name = display(top.value);
      if (!name || !top.h || ignored.test(name) || name.length > 100 || !/[\p{L}\p{N}]/u.test(name)) continue;
      for (const bottom of lines) {
        const gap = (bottom.y - top.y - top.h) / top.h;
        const offset = Math.abs(top.x - bottom.x) / top.h;
        if (gap < -0.2 || gap > 1.9 || !bottom.h || bottom.h > top.h * 1.4 || offset > 2) continue;
        const raw = bottom.value.trim();
        const handle = raw.split(separator)[0];
        const username = user(handle);
        if (ignored.test(username) || !valid(username)) continue;
        // Don't skip a handle and match its guild tag or a button underneath it.
        if (lines.some((l) => l.y > top.y + top.h * 0.8 && l.y < bottom.y - bottom.h * 0.5 &&
            Math.abs(l.x - top.x) < top.h * 1.3)) continue;
        const score =
          Math.min(1.5, top.h / bottom.h) * 32 +
          (pass === 0 ? 8 : 0) +
          top.conf * 0.32 +
          bottom.conf * 0.16 +
          Math.min(24, top.h * 0.24) -
          Math.abs(gap - 0.5) * 19 -
          offset * 18 +
          (handle !== raw ? 33 : 0) +
          (raw.startsWith("@") ? 20 : 0) -
          (name.length === 1 && top.conf < 65 ? 42 : 0) -
          (/^[A-Z]{2,5}$/.test(handle) ? 18 : 0);
        if (score >= 48) candidates.push({ name, username, score });
      }
    }
  }
  for (const c of candidates) {
    const matches = candidates.filter((v) => v.name === c.name && v.username === c.username);
    c.score += Math.min(18, (matches.length - 1) * 9);
  }
  candidates.sort((a, b) => b.score - a.score);
  const choices = [...alternates].slice(0, 30);
  const first = candidates[0];
  return { name: first?.name || "", username: first?.username || "", choices };
}
function discordScan(container, done, exit, android = false) {
  const el = (s) => container.querySelector(s);
  container.innerHTML = `<div class="scanner">
 <div class="scanHeader"><h2>Scan Discord</h2><button type="button" data-s="exit" aria-label="Close scanner">×</button></div>
 <p data-s="hint">Frame the display name and the username directly below it. Images stay on this device.</p>
 <div class="scanActions" data-s="get"><button type="button" data-s="camera">Camera</button><label class="fileChoice">Choose image<input hidden type="file" accept="image/*"></label></div>
 <p data-s="paste">You can also paste a screenshot here.</p>
 <video hidden autoplay muted playsinline></video><button hidden type="button" data-s="take">Capture</button>
 <div class="scanImage" hidden><canvas aria-label="Drag a box around the two lines of Discord text"></canvas></div>
 <div class="scanActions" data-s="tools" hidden><button type="button" data-s="reset">Full image</button><button type="button" data-s="rotate">Rotate</button><button type="button" class="use" data-s="read">Read text</button></div>
 <div role="status" aria-live="polite"></div>
 <div data-s="review" hidden><div class="scanReview"><b>Check both lines</b><button type="button" data-s="swap">Swap lines</button></div>
 <label>Discord name<input name="scanDisplay" autocomplete="off" spellcheck="false" maxlength="100"></label>
 <label>Discord username<input name="scanUser" autocomplete="off" spellcheck="false" autocapitalize="none" maxlength="100"></label>
 <label data-s="choices" hidden>Other detected text<select aria-label="Other detected text"></select></label>
 <button type="button" data-s="use" class="use">Use names</button></div></div>`;
  const ui = (k) => el("[data-s=" + k + "]"),
    box = el(".scanImage"),
    crop = el("canvas"),
    video = el("video"),
    name = el("[name=scanDisplay]"),
    username = el("[name=scanUser]"),
    msg = el("[role=status]");
  const image = document.createElement("canvas");
  let stream,
    worker,
    rect,
    start,
    closed = false,
    last = name,
    serial = 0,
    timer,
    sourceTicket = 0;
  function resetRead() {
    serial++;
    clearTimeout(timer);
    msg.textContent = "";
    ui("review").hidden = true;
    ui("read").disabled = false;
  }
  function stop() {
    sourceTicket++;
    if (stream) stream.getTracks().forEach((t) => t.stop());
    stream = null;
    video.srcObject = null;
    video.hidden = ui("take").hidden = true;
  }
  function release() {
    if (closed) return;
    closed = true;
    stop();
    resetRead();
    worker?.terminate();
    window.removeEventListener("paste", paste);
    image.width = crop.width = 0;
  }
  ui("exit").onclick = () => {
    release();
    exit();
  };
  ui("use").onclick = () => {
    const display = name.value.trim(),
      user = username.value.trim().replace(/^@/, "");
    if (!display && !user) {
      msg.textContent = "Check the names before applying.";
      return;
    }
    release();
    done(display, user);
  };
  name.onfocus = () => (last = name);
  username.onfocus = () => (last = username);
  el("select").onchange = (e) => {
    if (e.target.value) last.value = e.target.value.slice(0, 100);
    e.target.selectedIndex = 0;
    last.focus();
  };
  ui("swap").onclick = () => {
    const s = name.value;
    name.value = username.value;
    username.value = s;
  };
  function draw() {
    const g = crop.getContext("2d");
    g.drawImage(image, 0, 0, crop.width, crop.height);
    if (!rect) return;
    let [x, y, w, h] = rect;
    g.fillStyle = "#000b";
    g.beginPath();
    g.rect(0, 0, crop.width, crop.height);
    g.rect(x, y, w, h);
    g.fill("evenodd");
    g.strokeStyle = "#ff3359";
    g.lineWidth = Math.max(2, crop.width / 190);
    g.strokeRect(x, y, w, h);
  }
  const point = (e) => {
    const r = crop.getBoundingClientRect();
    return [
      Math.max(0, Math.min(crop.width, ((e.clientX - r.left) * crop.width) / r.width)),
      Math.max(0, Math.min(crop.height, ((e.clientY - r.top) * crop.height) / r.height)),
    ];
  };
  crop.onpointerdown = (e) => {
    if (!e.isPrimary) return;
    resetRead();
    crop.setPointerCapture(e.pointerId);
    start = point(e);
  };
  crop.onpointermove = (e) => {
    if (!start || !e.isPrimary) return;
    const [x, y] = point(e);
    rect = [Math.min(start[0], x), Math.min(start[1], y), Math.abs(x - start[0]), Math.abs(y - start[1])];
    draw();
  };
  crop.onpointerup = crop.onpointercancel = () => {
    start = null;
    if (rect && (rect[2] < 25 || rect[3] < 15)) {
      rect = null;
      draw();
    }
  };
  function full() {
    resetRead();
    rect = null;
    crop.width = image.width;
    crop.height = image.height;
    draw();
  }
  ui("reset").onclick = full;
  ui("rotate").onclick = () => {
    const c = document.createElement("canvas");
    c.width = image.height;
    c.height = image.width;
    const ctx = c.getContext("2d");
    ctx.translate(c.width, 0);
    ctx.rotate(Math.PI / 2);
    ctx.drawImage(image, 0, 0);
    image.width = c.width;
    image.height = c.height;
    image.getContext("2d").drawImage(c, 0, 0);
    full();
  };
  function capture(input, w, h) {
    if (!w || !h || closed) return;
    const scale = Math.min(1, 2500 / Math.max(w, h));
    image.width = Math.round(w * scale);
    image.height = Math.round(h * scale);
    image.getContext("2d").drawImage(input, 0, 0, image.width, image.height);
    stop();
    box.hidden = ui("tools").hidden = false;
    ui("paste").hidden = true;
    ui("hint").textContent =
      "Drag a box around both names to crop, or read the full image. Check dots, numbers and underscores.";
    full();
  }
  async function load(file) {
    if (!file) return;
    const ticket = ++sourceTicket;
    const url = typeof file === "string" ? file : URL.createObjectURL(file);
    try {
      const im = new Image();
      im.src = url;
      await im.decode();
      if (ticket === sourceTicket) capture(im, im.naturalWidth, im.naturalHeight);
    } catch {
      msg.textContent = "Could not read this image. Try a screenshot.";
    } finally {
      if (typeof file !== "string") URL.revokeObjectURL(url);
    }
  }
  const paste = (e) => {
    let file = e.clipboardData?.files?.[0];
    if (file && file.type.startsWith("image/")) {
      e.preventDefault();
      load(file);
    }
  };
  if (android) {
    ui("get").hidden = true;
    ui("paste").hidden = true;
    load("/frame");
  } else {
    window.addEventListener("paste", paste);
    el("input[type=file]").onchange = (e) => {
      const file = e.target.files?.[0];
      e.target.value = "";
      if (file) load(file);
    };
    ui("camera").onclick = async () => {
      stop();
      resetRead();
      const ticket = sourceTicket;
      try {
        const cam = await navigator.mediaDevices.getUserMedia({
          video: { facingMode: { ideal: "environment" }, width: { ideal: 1920 }, height: { ideal: 1080 } },
          audio: false,
        });
        if (closed || ticket !== sourceTicket) {
          cam.getTracks().forEach((t) => t.stop());
          return;
        }
        stream = cam;
        video.srcObject = cam;
        ui("take").hidden = video.hidden = false;
        box.hidden = ui("tools").hidden = true;
        await video.play();
      } catch {
        if (ticket !== sourceTicket) return;
        stop();
        msg.textContent = "Camera unavailable. Allow camera access or choose a screenshot.";
      }
    };
    ui("take").onclick = () => capture(video, video.videoWidth, video.videoHeight);
  }
  async function sample(hard) {
    const [x, y, w, h] = rect || [0, 0, image.width, image.height];
    const scale = Math.min(4, 1900 / Math.max(w, h), Math.max(1, 280 / h));
    const c = document.createElement("canvas");
    c.width = Math.round(w * scale) + 32;
    c.height = Math.round(h * scale) + 32;
    const g = c.getContext("2d", { willReadFrequently: true });
    g.fillStyle = "#fff";
    g.fillRect(0, 0, c.width, c.height);
    g.drawImage(image, x, y, w, h, 16, 16, c.width - 32, c.height - 32);
    const pixels = g.getImageData(16, 16, c.width - 32, c.height - 32),
      data = pixels.data;
    const hist = new Uint32Array(256);
    for (let i = 0; i < data.length; i += 4) {
      const v = (data[i] * 0.3 + data[i + 1] * 0.59 + data[i + 2] * 0.11) | 0;
      hist[v]++;
      data[i] = v;
    }
    function pct(n) {
      let left = (data.length / 4) * n;
      for (let i = 0; i < 256; i++) if ((left -= hist[i]) < 0) return i;
      return 255;
    }
    const dark = pct(0.5) < 130,
      lo = pct(dark ? 0.62 : 0.004),
      hi = pct(dark ? 0.996 : 0.38);
    for (let i = 0; i < data.length; i += 4) {
      let v = (data[i] - lo) / Math.max(hi - lo, 18);
      if (dark) v = 1 - v;
      data[i] = data[i + 1] = data[i + 2] = hard ? (v < 0.63 ? 0 : 255) : 255 * (v - 0.06) * 1.12;
      data[i + 3] = 255;
    }
    g.putImageData(pixels, 16, 16);
    const blob = await new Promise((r) => c.toBlob(r, "image/png"));
    return blob.arrayBuffer();
  }
  // Older Android WebViews do not route worker subrequests to shouldInterceptRequest.
  // Read the four packaged assets from the main frame and transfer the binary buffers once.
  async function packagedEngine() {
    const files = await Promise.all(
      ["tesseract-core-lstm.js", "recognize.js", "tesseract-core-lstm.wasm", "eng.traineddata"].map(
        async (file) => {
          const response = await fetch("/scan/" + file);
          if (!response.ok) throw Error("Missing engine asset");
          return response.arrayBuffer();
        },
      ),
    );
    return {
      url: URL.createObjectURL(new Blob([files[0], "\n;\n", files[1]], { type: "application/javascript" })),
      bundle: { wasm: files[2], model: files[3] },
    };
  }
  ui("read").onclick = async () => {
    resetRead();
    const id = serial;
    ui("read").disabled = true;
    msg.textContent = "Reading on this device…";
    const fail = () => {
      if (id !== serial) return;
      worker?.terminate();
      worker = null;
      resetRead();
      msg.textContent = "Could not start the scanner. Try again or enter the names manually.";
    };
    timer = setTimeout(fail, 45000);
    try {
      const images = [await sample(false)];
      if ((rect?.[3] || image.height) < 650) images.push(await sample(true));
      if (id !== serial) return;
      let bundle;
      if (!worker) {
        if (android) {
          const packaged = await packagedEngine();
          try {
            if (id !== serial || closed) return;
            worker = new Worker(packaged.url);
            bundle = packaged.bundle;
          } finally {
            URL.revokeObjectURL(packaged.url);
          }
        } else worker = new Worker("/scan/recognize.js");
      }
      worker.onerror = fail;
      worker.onmessage = ({ data }) => {
        if (id !== serial || data.id !== id) return;
        if (data.error) return fail();
        clearTimeout(timer);
        ui("read").disabled = false;
        const pair = discordPair(data.results);
        name.value = pair.name.slice(0, 100);
        username.value = pair.username.slice(0, 100);
        last = name;
        msg.textContent = pair.username
          ? "Display name first, username second. Correct any misreads."
          : pair.choices.length
            ? "No clear pair. Crop closer or choose the detected text below."
            : "No text found. Crop closer or type both names.";
        ui("review").hidden = false;
        ui("choices").hidden = (pair.choices.length <= 2 && !!pair.username) || !pair.choices.length;
        el("select").replaceChildren(
          new Option("Fill the last selected field", ""),
          ...pair.choices.map((v) => new Option(v, v)),
        );
        ui("use").scrollIntoView({ block: "nearest" });
      };
      worker.postMessage({ id, images, bundle }, bundle ? [...images, bundle.wasm, bundle.model] : images);
    } catch {
      fail();
    }
  };
  return release;
}
