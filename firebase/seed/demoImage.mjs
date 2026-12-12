// Generated demo photos for the seed: a vertical colour gradient with a soft spot in the
// middle (the same pattern as DemoImages.kt in the app), encoded as PNG with Node's zlib.
import { deflateSync } from 'node:zlib';

const CRC_TABLE = Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});

function crc32(bytes) {
  let c = 0xffffffff;
  for (const b of bytes) c = CRC_TABLE[(c ^ b) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}

function chunk(type, data) {
  const typeAndData = Buffer.concat([Buffer.from(type, 'ascii'), data]);
  const out = Buffer.alloc(12 + data.length);
  out.writeUInt32BE(data.length, 0);
  typeAndData.copy(out, 4);
  out.writeUInt32BE(crc32(typeAndData), 8 + data.length);
  return out;
}

const hex = (color) => [1, 3, 5].map((i) => parseInt(color.slice(i, i + 2), 16));

/** RGB PNG of width x height; each row uses the "Sub" filter, which compresses gradients well. */
function encodePng(width, height, pixel) {
  const stride = width * 3 + 1;
  const raw = Buffer.alloc(stride * height);
  for (let y = 0; y < height; y++) {
    raw[y * stride] = 1; // filter type: Sub
    let previous = [0, 0, 0];
    for (let x = 0; x < width; x++) {
      const rgb = pixel(x, y);
      for (let c = 0; c < 3; c++) raw[y * stride + 1 + x * 3 + c] = (rgb[c] - previous[c]) & 0xff;
      previous = rgb;
    }
  }
  const header = Buffer.alloc(13);
  header.writeUInt32BE(width, 0);
  header.writeUInt32BE(height, 4);
  header[8] = 8; // bit depth
  header[9] = 2; // colour type: RGB
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', header),
    chunk('IDAT', deflateSync(raw, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ]);
}

/** Base64 PNG: gradient top -> bottom, white circles (18 % and 85 %) in the middle. */
export function demoPhotoBase64(top, bottom, width, height) {
  const a = hex(top);
  const b = hex(bottom);
  const cx = width / 2;
  const cy = height / 2;
  const unit = Math.min(width, height);
  const circles = [[unit * 0.34, 0.18], [unit * 0.14, 0.85]];
  const png = encodePng(width, height, (x, y) => {
    const t = height > 1 ? y / (height - 1) : 0;
    let rgb = a.map((v, i) => v + (b[i] - v) * t);
    const d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
    for (const [radius, alpha] of circles) {
      const coverage = Math.min(1, Math.max(0, radius - d + 0.5)); // 1px anti-aliased edge
      const mix = alpha * coverage;
      rgb = rgb.map((v) => v + (255 - v) * mix);
    }
    return rgb.map((v) => Math.round(v));
  });
  return png.toString('base64');
}
