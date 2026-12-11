// 불장콘(불장연구소 운영 팩): Google Noto 움직이는 이모지(CC BY 4.0) + 외곽선 한글 글자 → 200×200 · 24프레임 · 무한 반복 GIF, 대표 그림 cover.png
// 그림 원본은 https://fonts.gstatic.com/s/e/notoemoji/latest/<코드>/512.gif 를 noto/ 에 받아 둔다(없으면 받는다, .gitignore).
// 결과는 두 앱 public/emoticons/bulljang/NN.gif · cover.png, 시드 값(용량·지문)은 화면에 찍는다(shared V326 시드).
// 사용: node bulljang/build.mjs [의존성 있는 robotikon 폴더 — 생략하면 이 폴더의 위]
import { createHash } from 'node:crypto'
import { createRequire } from 'node:module'
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'

const RK = process.argv[2] ?? join(import.meta.dirname, '..')
const req = createRequire(join(RK, 'package.json'))
const { Resvg } = req('@resvg/resvg-js')
const { GIFEncoder, applyPalette, quantize } = req('gifenc')
const { PNG } = req('pngjs')
const { GifReader } = req('omggif')

const HERE = import.meta.dirname
const OUT = 200
const FRAMES = 24
const ALPHA_CUT = 128
const FONTS = ['C:/Windows/Fonts/malgunbd.ttf', 'C:/Windows/Fonts/NotoSansKR-VF.ttf']
const FONT = "'Malgun Gothic', sans-serif"
const RED = '#FF4D5E', BLUE = '#4D9BFF', YELLOW = '#FFC83D', GREEN = '#3DDC84'

/** [Noto 코드, 글자, 글자 색, 이름표] — 차례 = 팩 안 차례 */
const items = [
  ['1f680', '가즈아!', RED, '가즈아'], ['1f4c8', '떡상', RED, '떡상'], ['1f4c9', '떡락ㅠ', BLUE, '떡락'], ['1f48e', '존버', YELLOW, '존버'],
  ['1f4a7', '물타기', BLUE, '물타기'], ['1fa99', '익절!', RED, '익절'], ['2702_fe0f', '손절..', BLUE, '손절'], ['1f525', '풀매수', RED, '풀매수'],
  ['1f402', '상한가!', RED, '상한가'], ['1f43b', '하한가..', BLUE, '하한가'], ['1fae0', '멘붕', YELLOW, '멘붕'], ['1f64f', '제발..', YELLOW, '제발'],
  ['1f911', '부자 각', GREEN, '부자각'], ['1f41c', '개미', YELLOW, '개미'], ['1f631', '물렸다', BLUE, '물렸다'], ['1f973', '수익 인증', RED, '수익인증'],
]
const APPS = ['user-web', 'admin-web'].map((a) => join(HERE, '..', '..', 'apps', a, 'public', 'emoticons', 'bulljang'))
const NOTO = join(HERE, 'noto')

/** 원본 GIF → 프레임(512 RGBA, 처리 방식 반영) + 시작 시각(ms) */
function readGif(file) {
  const buf = readFileSync(file)
  const r = new GifReader(buf)
  const w = r.width, h = r.height
  const canvas = new Uint8Array(w * h * 4)
  const frames = []
  let t = 0
  for (let i = 0; i < r.numFrames(); i++) {
    const info = r.frameInfo(i)
    const before = info.disposal === 3 ? canvas.slice() : null
    r.decodeAndBlitFrameRGBA(i, canvas)
    frames.push({ at: t, rgba: canvas.slice() })
    t += Math.max(2, info.delay) * 10
    if (info.disposal === 2) {
      for (let y = info.y; y < info.y + info.height; y++) canvas.fill(0, (y * w + info.x) * 4, (y * w + info.x + info.width) * 4)
    } else if (before) canvas.set(before)
  }
  return { w, h, frames, total: t }
}

function say(x, y, text, size, fill) {
  const base = `x="${x}" y="${y}" text-anchor="middle" font-family="${FONT}" font-weight="700" font-size="${size}" stroke-linejoin="round"`
  return `<text ${base} fill="#fff" stroke="#fff" stroke-width="${size * 0.38}">${text}</text>`
    + `<text ${base} fill="${fill}" stroke="#0E1F4D" stroke-width="${size * 0.17}" paint-order="stroke">${text}</text>`
}

function encodeGif(frames, delayMs) {
  const opaque = []
  for (const rgba of frames) for (let p = 0; p < rgba.length; p += 4) if (rgba[p + 3] >= ALPHA_CUT) opaque.push(rgba[p], rgba[p + 1], rgba[p + 2], 255)
  const palette = quantize(new Uint8Array(opaque), 255, { format: 'rgb565' })
  const tIndex = palette.length
  palette.push([0, 0, 0])
  const gif = GIFEncoder()
  const loopCs = Math.round((delayMs * FRAMES) / 10)
  frames.forEach((rgba, i) => {
    const index = applyPalette(rgba, palette.slice(0, tIndex), 'rgb565')
    for (let p = 0; p < index.length; p++) if (rgba[p * 4 + 3] < ALPHA_CUT) index[p] = tIndex
    const cs = Math.round(((i + 1) * loopCs) / FRAMES) - Math.round((i * loopCs) / FRAMES)
    gif.writeFrame(index, OUT, OUT, { palette: i === 0 ? palette : undefined, delay: cs * 10, repeat: 0, transparent: true, transparentIndex: tIndex, dispose: 2 })
  })
  gif.finish()
  return gif.bytes()
}

/** 원본이 없으면 받는다 */
async function ensureSource(code) {
  const file = join(NOTO, `${code}.gif`)
  if (existsSync(file)) return file
  const res = await fetch(`https://fonts.gstatic.com/s/e/notoemoji/latest/${code}/512.gif`)
  if (!res.ok) throw new Error(`${code}: ${res.status}`)
  writeFileSync(file, Buffer.from(await res.arrayBuffer()))
  return file
}

/** 원본 한 프레임(RGBA) + 글자 → 200px RGBA */
function compose(src, rgba, text, color, size, art = 148) {
  const png = new PNG({ width: src.w, height: src.h })
  png.data = Buffer.from(rgba)
  const b64 = PNG.sync.write(png).toString('base64')
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="${OUT}" height="${OUT}" viewBox="0 0 ${OUT} ${OUT}">`
    + `<image x="${(OUT - art) / 2}" y="6" width="${art}" height="${art}" xlink:href="data:image/png;base64,${b64}"/>`
    + say(100, 188, text, size, color) + `</svg>`
  const out = new Resvg(svg, { fitTo: { mode: 'width', value: OUT }, font: { fontFiles: FONTS, loadSystemFonts: false, defaultFontFamily: 'Malgun Gothic' } }).render().asPng()
  return out
}

mkdirSync(NOTO, { recursive: true })
for (const dir of APPS) mkdirSync(dir, { recursive: true })
const write = (name, bytes) => { for (const dir of APPS) writeFileSync(join(dir, name), bytes) }
const sha = (b) => createHash('sha256').update(b).digest('hex')
const seed = []
for (const [no, [code, text, color, label]] of items.entries()) {
  const src = readGif(await ensureSource(code))
  const len = [...text].length
  const size = len <= 2 ? 40 : len === 3 ? 38 : len === 4 ? 34 : 30
  const frames = []
  for (let k = 0; k < FRAMES; k++) {
    const at = (k * src.total) / FRAMES
    const fr = src.frames.findLast((f) => f.at <= at) ?? src.frames[0]
    frames.push(PNG.sync.read(compose(src, fr.rgba, text, color, size)).data)
  }
  const bytes = Buffer.from(encodeGif(frames, src.total / FRAMES))
  const name = `${String(no + 1).padStart(2, '0')}.gif`
  write(name, bytes)
  seed.push(`        (${no + 1}, 'EMOTICON', 'GIF', ${bytes.length}, ${FRAMES}, true, '${sha(bytes)}', '/emoticons/bulljang/${name}', '${label}'),`)
}
// 대표 그림 — 로켓 첫 프레임 + 「불장콘」
{
  const src = readGif(await ensureSource('1f680'))
  const cover = Buffer.from(compose(src, src.frames[0].rgba, '불장콘', RED, 40))
  write('cover.png', cover)
  seed.push(`        (0, 'COVER', 'PNG', ${cover.length}, 1, true, '${sha(cover)}', '/emoticons/bulljang/cover.png', NULL);`)
}
console.log(seed.join('\n'))
