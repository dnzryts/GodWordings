// Pictures are stored in Firestore as base64 text (no paid storage), sized like the phone app does.

function load(file: File): Promise<HTMLImageElement> {
  return new Promise((ok, fail) => {
    const img = new Image();
    img.onload = () => ok(img);
    img.onerror = () => fail(new Error("Couldn't read that picture"));
    img.src = URL.createObjectURL(file);
  });
}
const b64 = (dataUrl: string) => dataUrl.slice(dataUrl.indexOf(',') + 1);

/** Logo / pastor photo: keeps transparency (PNG), longest side ≤ [max], under ~650 KB. */
export async function fitPng(file: File, max: number): Promise<string> {
  const img = await load(file);
  for (let side = max; side >= 300; side -= 150) {
    const s = Math.min(1, side / Math.max(img.width, img.height));
    const c = document.createElement('canvas');
    c.width = Math.round(img.width * s); c.height = Math.round(img.height * s);
    c.getContext('2d')!.drawImage(img, 0, 0, c.width, c.height);
    const data = b64(c.toDataURL('image/png'));
    if (data.length < 870_000) return data;
  }
  throw new Error('That picture is too large. Try a smaller one.');
}

/** Verse-card background: portrait 1080×1350 crop, JPEG under ~600 KB. */
export async function coverJpeg(file: File, w = 1080, h = 1350): Promise<string> {
  const img = await load(file);
  const c = document.createElement('canvas');
  c.width = w; c.height = h;
  const want = w / h, have = img.width / img.height;
  let sx = 0, sy = 0, sw = img.width, sh = img.height;
  if (have > want) { sw = img.height * want; sx = (img.width - sw) / 2; } else { sh = img.width / want; sy = (img.height - sh) / 2; }
  c.getContext('2d')!.drawImage(img, sx, sy, sw, sh, 0, 0, w, h);
  for (const q of [0.82, 0.72, 0.6, 0.5]) {
    const data = b64(c.toDataURL('image/jpeg', q));
    if (data.length < 800_000) return data;
  }
  return b64(c.toDataURL('image/jpeg', 0.4));
}

/** Small logo for the public page (≤ 256 px). */
export async function smallPngFromBase64(data: string, max = 256): Promise<string> {
  const img = await new Promise<HTMLImageElement>((ok, fail) => {
    const i = new Image(); i.onload = () => ok(i); i.onerror = () => fail(new Error('bad image'));
    i.src = `data:image/*;base64,${data}`;
  });
  const s = Math.min(1, max / Math.max(img.width, img.height));
  const c = document.createElement('canvas');
  c.width = Math.round(img.width * s); c.height = Math.round(img.height * s);
  c.getContext('2d')!.drawImage(img, 0, 0, c.width, c.height);
  return b64(c.toDataURL('image/png'));
}

export const dataUrl = (base64: string) =>
  `data:${base64.startsWith('/9j/') ? 'image/jpeg' : base64.startsWith('UklG') ? 'image/webp' : 'image/png'};base64,${base64}`;
