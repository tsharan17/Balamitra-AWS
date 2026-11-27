// Browser-side de-identification. Same rules as backend/src/balamitra/deidentify.py
// and the Android Deidentifier: runs BEFORE anything is sent to the cloud.

export const CHILD = "<CHILD>";
export const PERSON = "<PERSON>";

const W = "[\\p{L}\\p{M}\\p{N}_]"; // letter, combining mark (Indic vowel signs), digit
const NB = `(?<!${W})`;
const NA = `(?!${W})`;

const EMAIL = /[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/g;
const AADHAAR = /(?<!\d)\d{4}[\s-]?\d{4}[\s-]?\d{4}(?!\d)/g;
const PHONE = /(?<!\d)(?:\+?91[\s-]?|0)?[6-9]\d(?:[\s-]?\d){8}(?!\d)/g;
const DATE = /(?<!\d)(?:\d{1,2}[/.-]\d{1,2}[/.-]\d{2,4}|\d{4}-\d{2}-\d{2})(?!\d)/g;
const LONGNUM = /(?<![\d.])\d{8,}(?![\d.])/g;

const NAME_TOKEN = "([A-Z][a-zA-Z]+|[\\u0900-\\u097F\\u0C00-\\u0C7F]+)";
const PHRASES = [
  "(?:[Mm]y name is|[Nn]ame is|[Nn]amed|[Cc]alled|[Mm]other(?: is)?|[Ff]ather(?: is)?|[Gg]uardian(?: is)?|[Mm]rs?\\.?|[Mm]s\\.?|[Ss]mt\\.?|[Ss]ri|[Ss]hri|[Dd]r\\.?)\\s+",
  "(?:నా పేరు|పేరు|తల్లి|తండ్రి|అమ్మ|నాన్న|శ్రీమతి|శ్రీ)\\s+",
  "(?:मेरा नाम|नाम|माँ|माता|पिता|श्रीमती|श्री)\\s+",
];
const PHRASE_RE = new RegExp(`(${PHRASES.join("|")})${NAME_TOKEN}`, "gu");
const HONORIFIC_RE = new RegExp(`${NB}([A-Z][a-zA-Z]+|[\\u0900-\\u097F\\u0C00-\\u0C7F]+)(\\s+(?:garu|gaaru|ji|గారు|जी))${NA}`, "gu");
const STOP = new Set(["is", "was", "the", "a", "an", "and", "not", "has", "had", "child", "baby", "boy", "girl", "said", "told", "came", "says"]);

const isIndic = (s: string) => /[ऀ-ॿఀ-౿]/.test(s);
const esc = (s: string) => s.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");

export interface DeidResult {
  text: string;
  counts: Record<"child" | "person" | "phone" | "id" | "email" | "date" | "number", number>;
}

export function deidentify(text: string, childNames: string[] = [], otherNames: string[] = []): DeidResult {
  const counts: DeidResult["counts"] = { child: 0, person: 0, phone: 0, id: 0, email: 0, date: 0, number: 0 };
  if (!text) return { text: "", counts };
  let out = text;
  const sub = (re: RegExp, repl: string, key: keyof DeidResult["counts"]) => {
    out = out.replace(re, () => { counts[key]++; return repl; });
  };
  sub(EMAIL, "<EMAIL>", "email");
  sub(AADHAAR, "<ID>", "id");
  sub(PHONE, "<PHONE>", "phone");
  sub(DATE, "<DATE>", "date");
  sub(LONGNUM, "<NUMBER>", "number");

  const groups: [string[], string, keyof DeidResult["counts"]][] = [[childNames, CHILD, "child"], [otherNames, PERSON, "person"]];
  for (const [names, repl, key] of groups) {
    const uniq = [...new Set(names.filter((n) => n && n.trim().length >= 2))].sort((a, b) => b.length - a.length);
    for (const name of uniq) {
      const re = isIndic(name) ? new RegExp(NB + esc(name.trim()), "gu") : new RegExp(NB + esc(name.trim()) + NA, "giu");
      sub(re, repl, key);
    }
  }
  out = out.replace(PHRASE_RE, (m, prefix: string, name: string) => {
    if (STOP.has(name.toLowerCase()) || name.startsWith("<")) return m;
    counts.person++;
    return prefix + PERSON;
  });
  out = out.replace(HONORIFIC_RE, (m, name: string, suffix: string) => {
    if (STOP.has(name.toLowerCase())) return m;
    counts.person++;
    return PERSON + suffix;
  });
  return { text: out, counts };
}

export const reidentify = (text: string, displayName: string) => text.split(CHILD).join(displayName);
