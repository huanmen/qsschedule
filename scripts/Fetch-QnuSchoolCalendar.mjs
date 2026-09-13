#!/usr/bin/env node
import { execFile } from "node:child_process";
import { promisify } from "node:util";
import { mkdtemp, readFile, rm, writeFile } from "node:fs/promises";
import os from "node:os";
import path from "node:path";
import process from "node:process";
import { fileURLToPath } from "node:url";

const execFileAsync = promisify(execFile);
const DEFAULT_URL = "https://www.qztc.edu.cn/jwc/2026/0608/c1025a293737/page.htm";
const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");

function option(name, fallback = "") {
  const index = process.argv.indexOf(name);
  return index >= 0 ? process.argv[index + 1] || fallback : fallback;
}

async function findCalendarArticle(searchUrl, schoolYear) {
  const html = await getText(searchUrl);
  const links = [...html.matchAll(/<a\b[^>]*href=["']([^"']+)["'][^>]*>([\s\S]*?)<\/a>/gi)]
    .map(match => ({ url: new URL(match[1].replaceAll("&amp;", "&"), searchUrl).href, text: match[2].replace(/<[^>]+>/g, "").replace(/\s+/g, " ").trim() }))
    .filter(link => /校历/.test(link.text) && (!schoolYear || link.text.includes(schoolYear)));
  if (!links.length) throw new Error("搜索结果中没有找到目标学年校历文章");
  return links[0].url;
}

async function getText(url) {
  const response = await fetch(url, { redirect: "follow", signal: AbortSignal.timeout(20_000) });
  if (!response.ok) throw new Error(`${response.status} ${response.statusText}: ${url}`);
  return response.text();
}

async function getBytes(url) {
  const response = await fetch(url, { redirect: "follow", signal: AbortSignal.timeout(30_000) });
  if (!response.ok) throw new Error(`${response.status} ${response.statusText}: ${url}`);
  return Buffer.from(await response.arrayBuffer());
}

function htmlTitle(html) {
  return html.match(/<title[^>]*>([\s\S]*?)<\/title>/i)?.[1]?.replace(/<[^>]+>/g, "").trim() || "泉州师范学院校历";
}

function pdfUrl(pageUrl, html) {
  const source = html.match(/class=["'][^"']*wp_pdf_player[^"']*["'][^>]*src=["']([^"']+)/i)?.[1]
    || html.match(/<iframe[^>]+src=["']([^"']+pdf[^"']*)/i)?.[1];
  if (!source) throw new Error("校历文章中没有找到 PDF 附件");
  const decoded = source.replaceAll("&amp;", "&");
  const file = new URL(decoded, pageUrl);
  const queryFile = file.searchParams.get("file");
  return queryFile ? new URL(queryFile, file).href : file.href;
}

function datesIn(text, baseYear) {
  const dates = [];
  const pattern = /(20\d{2})?[年./-]?(\d{1,2})月(\d{1,2})日/g;
  for (const match of text.matchAll(pattern)) {
    const year = Number(match[1] || baseYear);
    const month = Number(match[2]);
    const day = Number(match[3]);
    if (month < 1 || month > 12 || day < 1 || day > 31) continue;
    const value = new Date(Date.UTC(year, month - 1, day));
    if (value.getUTCFullYear() !== year || value.getUTCMonth() !== month - 1 || value.getUTCDate() !== day) continue;
    dates.push(value.toISOString().slice(0, 10));
  }
  return [...new Set(dates)];
}

function schoolYear(title, text) {
  const match = `${title}\n${text}`.match(/(20\d{2})\s*[-—至]\s*(20\d{2})\s*学年/);
  return match ? `${match[1]}-${match[2]}` : null;
}

function parseCalendar(title, sourceUrl, pdfUrlValue, text) {
  const year = Number(schoolYear(title, text)?.slice(0, 4) || new Date().getFullYear());
  const days = new Map();
  const events = [];
  const lines = text.split(/\r?\n/).map(line => line.replace(/\s+/g, " ").trim()).filter(Boolean);
  for (const line of lines) {
    const found = datesIn(line, year);
    if (!found.length) continue;
    const kind = /调休|补班|上班|补课/.test(line) ? "MAKEUP" : /放假|休息|假期|寒假|暑假|节/.test(line) ? "HOLIDAY" : null;
    if (!kind) continue;
    const name = line.replace(/20\d{2}[年./-]?|\d{1,2}月\d{1,2}日/g, "").replace(/[：:，,。；;]/g, " ").trim().slice(0, 80) || "校历安排";
    found.forEach(date => days.set(date, { date, name, kind }));
    events.push({ name, kind, startDate: found[0], endDate: found.at(-1), sourceText: line.slice(0, 240) });
  }
  const startLine = lines.find(line => /开学|报到|注册/.test(line) && datesIn(line, year).length);
  const endLine = [...lines].reverse().find(line => /放假|学期结束|假期开始/.test(line) && datesIn(line, year).length);
  return {
    format: "qztc-school-calendar/v1",
    title,
    schoolYear: schoolYear(title, text),
    sourceUrl,
    pdfUrl: pdfUrlValue,
    fetchedAt: new Date().toISOString(),
    semester: { startDate: datesIn(startLine || "", year)[0] || null, endDate: datesIn(endLine || "", year).at(-1) || null },
    days: [...days.values()].sort((a, b) => a.date.localeCompare(b.date)),
    events: events.filter((event, index, all) => all.findIndex(item => item.startDate === event.startDate && item.name === event.name) === index),
  };
}

async function extractPdf(pdfPath, workDir) {
  try {
    const output = await execFileAsync("pdftotext", ["-layout", pdfPath, "-"], { maxBuffer: 8 * 1024 * 1024 });
    if (output.stdout.trim()) return output.stdout;
  } catch {
    // Continue to the OCR fallback for image-only PDFs.
  }
  const prefix = path.join(workDir, "page");
  try {
    await execFileAsync("pdftoppm", ["-png", "-r", "180", pdfPath, prefix], { maxBuffer: 1024 * 1024 });
    const pages = [];
    for (const file of ["page-1.png", "page-2.png", "page-3.png"]) {
      try { pages.push((await execFileAsync("tesseract", [path.join(workDir, file), "stdout", "-l", "chi_sim+eng"], { maxBuffer: 8 * 1024 * 1024 })).stdout); } catch { /* page does not exist */ }
    }
    if (pages.join("\n").trim()) return pages.join("\n");
  } catch { /* OCR tools are optional on the developer machine. */ }
  throw new Error("校历 PDF 是图片格式，当前环境没有可用的中文 OCR；请安装 Tesseract 并重试");
}

async function main() {
  const searchUrl = option("--search-url");
  const inputUrl = searchUrl ? await findCalendarArticle(searchUrl, option("--school-year")) : option("--url", DEFAULT_URL);
  const out = option("--out", path.join(root, "web", "campus-map", "data", "school-calendar.json"));
  const html = await getText(inputUrl);
  const attachment = pdfUrl(inputUrl, html);
  const workDir = await mkdtemp(path.join(os.tmpdir(), "qnu-calendar-"));
  const pdfPath = path.join(workDir, "calendar.pdf");
  try {
    await writeFile(pdfPath, await getBytes(attachment));
    const parsed = parseCalendar(htmlTitle(html), inputUrl, attachment, await extractPdf(pdfPath, workDir));
    await writeFile(out, `${JSON.stringify(parsed, null, 2)}\n`, "utf8");
    console.log(JSON.stringify({ out, schoolYear: parsed.schoolYear, days: parsed.days.length, events: parsed.events.length, pdfUrl: attachment }));
  } finally { await rm(workDir, { recursive: true, force: true }); }
}

main().catch(error => { console.error(error.message); process.exitCode = 1; });
