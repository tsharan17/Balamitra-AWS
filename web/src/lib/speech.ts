// Browser speech-to-text via the Web Speech API (Chrome/Edge/Android Chrome).
// The browser vendor's speech service does the recognition; we only receive text.
import type { Lang } from "./api";

const LOCALES: Record<Lang, string> = { en: "en-IN", te: "te-IN", hi: "hi-IN" };

// eslint-disable-next-line @typescript-eslint/no-explicit-any
type Rec = any;

export function speechSupported(): boolean {
  const w = window as unknown as Record<string, unknown>;
  return Boolean(w.SpeechRecognition || w.webkitSpeechRecognition);
}

export function startDictation(lang: Lang, onText: (text: string, final: boolean) => void, onEnd: (err?: string) => void): () => void {
  const w = window as unknown as Record<string, new () => Rec>;
  const Ctor = w.SpeechRecognition || w.webkitSpeechRecognition;
  if (!Ctor) { onEnd("unsupported"); return () => {}; }
  const rec: Rec = new Ctor();
  rec.lang = LOCALES[lang];
  rec.interimResults = true;
  rec.continuous = true;
  let finalText = "";
  rec.onresult = (ev: Rec) => {
    let interim = "";
    for (let i = ev.resultIndex; i < ev.results.length; i++) {
      const r = ev.results[i];
      if (r.isFinal) finalText += r[0].transcript + " ";
      else interim += r[0].transcript;
    }
    onText((finalText + interim).trim(), !interim);
  };
  rec.onerror = (ev: Rec) => onEnd(ev.error || "error");
  rec.onend = () => onEnd();
  rec.start();
  return () => rec.stop();
}
