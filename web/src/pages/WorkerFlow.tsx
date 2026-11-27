import { useEffect, useMemo, useRef, useState } from "react";
import { DEMO_CHILDREN, rosterFor, type DemoChild } from "../data/children";
import { ApiError, extractObservation, parentMessage, type Engine, type Lang, type ObservationRecord } from "../lib/api";
import { deidentify, reidentify } from "../lib/deidentify";
import { offlineParse } from "../lib/offlineParser";
import { speechSupported, startDictation } from "../lib/speech";
import { activitiesFor } from "../lib/activities";
import { DOMAIN_LABEL, LANG_LABEL, SAMPLES, t } from "../lib/i18n";

type Decision = { kind: "do" | "skip"; activityId: string } | null;

function ageLabel(m: number) {
  return `${Math.floor(m / 12)}y ${m % 12}m`;
}

export default function WorkerFlow({ lang, setLang }: { lang: Lang; setLang: (l: Lang) => void }) {
  const [child, setChild] = useState<DemoChild>(DEMO_CHILDREN[0]);
  const [note, setNote] = useState("");
  const [listening, setListening] = useState(false);
  const [micError, setMicError] = useState<string | null>(null);
  const stopRef = useRef<() => void>(() => {});
  const [simulateOffline, setSimulateOffline] = useState(false);

  const [busy, setBusy] = useState(false);
  const [record, setRecord] = useState<ObservationRecord | null>(null);
  const [engine, setEngine] = useState<Engine | null>(null);
  const [fallbackReason, setFallbackReason] = useState<string | null>(null);

  const [activityIdx, setActivityIdx] = useState(0);
  const [decision, setDecision] = useState<Decision>(null);

  const [parentBusy, setParentBusy] = useState(false);
  const [parentMsg, setParentMsg] = useState<{ message: string; tip: string; notice: string; ms: number } | null>(null);
  const [parentErr, setParentErr] = useState<string | null>(null);

  const roster = useMemo(() => rosterFor(child), [child]);
  const masked = useMemo(() => deidentify(note, roster.childNames, roster.otherNames), [note, roster]);
  const maskedCount = Object.values(masked.counts).reduce((a, b) => a + b, 0);
  const displayName = child.names[lang];

  useEffect(() => { // reset downstream state when inputs change
    setRecord(null); setEngine(null); setParentMsg(null); setDecision(null); setActivityIdx(0); setFallbackReason(null);
  }, [child, lang]);

  const toggleMic = () => {
    if (listening) { stopRef.current(); return; }
    setMicError(null);
    setListening(true);
    stopRef.current = startDictation(lang, (text) => setNote(text), (err) => {
      setListening(false);
      if (err && err !== "no-speech" && err !== "aborted") setMicError(err === "unsupported" ? "Voice input needs Chrome or Edge." : `Mic: ${err}`);
    });
  };

  const useSample = (s: string) => setNote(s.replace("{name}", displayName).replace("{caregiver}", child.caregiver[lang]));

  const submit = async () => {
    if (!masked.text.trim()) return;
    setBusy(true); setParentMsg(null); setDecision(null); setActivityIdx(0); setFallbackReason(null);
    try {
      if (simulateOffline) throw new ApiError(0, "simulated_offline");
      const { data, ms } = await extractObservation(masked.text, lang, { pid: child.pid, age_months: child.ageMonths, sex: child.sex });
      setRecord(data.record);
      setEngine({ kind: "cloud", label: "Cloud LLM · Amazon Bedrock", model_id: data.engine.model_id, latency_ms: ms });
    } catch (e) {
      const reason = e instanceof ApiError ? (e.status === 503 ? "cloud model unavailable" : e.message === "simulated_offline" ? "offline (simulated)" : e.status ? `HTTP ${e.status}` : "no network") : "error";
      setRecord(offlineParse(note));
      setEngine({ kind: "offline", label: "Offline rule-based fallback (keyword matching, no AI)" });
      setFallbackReason(reason);
    } finally {
      setBusy(false);
    }
  };

  const activities = record ? activitiesFor(record.primary_domain, child.ageMonths) : [];
  const activity = activities.length ? activities[activityIdx % activities.length] : null;

  const writeParent = async () => {
    if (!record) return;
    setParentBusy(true); setParentErr(null);
    try {
      const { data, ms } = await parentMessage(lang, {
        age_months: child.ageMonths, sex: child.sex, foods: record.foods,
        observations: record.observations.map((o) => o.text_en),
        growth_status: "unknown",
        activity: decision?.kind === "do" && activity ? activity.text.en : undefined,
      });
      setParentMsg({ message: reidentify(data.message, displayName), tip: reidentify(data.home_tip, displayName), notice: data.safety_notice, ms });
    } catch (e) {
      setParentErr(e instanceof ApiError && e.status === 503 ? "Cloud model unavailable. Try again in a moment." : "Could not reach the server.");
    } finally {
      setParentBusy(false);
    }
  };

  return (
    <div className="flow">
      <section className="card">
        <div className="row between">
          <h2>{t("pickChild", lang)}</h2>
          <div className="seg" role="group" aria-label="Language">
            {(["te", "hi", "en"] as Lang[]).map((l) => (
              <button key={l} className={l === lang ? "on" : ""} onClick={() => setLang(l)}>{LANG_LABEL[l]}</button>
            ))}
          </div>
        </div>
        <div className="kids">
          {DEMO_CHILDREN.map((c) => (
            <button key={c.pid} className={`kid ${c.pid === child.pid ? "on" : ""}`} onClick={() => setChild(c)}>
              <span className="kid-name">{c.names[lang]}</span>
              <span className="kid-meta">{c.sex === "F" ? "♀" : "♂"} · {ageLabel(c.ageMonths)}</span>
            </button>
          ))}
        </div>
      </section>

      <section className="card">
        <h2>{t("speak", lang)}</h2>
        <div className="row gap">
          <button className={`mic ${listening ? "live" : ""}`} onClick={toggleMic} disabled={!speechSupported()}
            aria-pressed={listening}>
            <span className="mic-dot" aria-hidden /> {listening ? t("stop", lang) : t("mic", lang)}
          </button>
          {!speechSupported() && <span className="hint">Voice input needs Chrome or Edge. You can type instead.</span>}
          {micError && <span className="hint warn">{micError}</span>}
        </div>
        <textarea value={note} onChange={(e) => setNote(e.target.value)} rows={4} maxLength={1500}
          placeholder={lang === "te" ? "ఉదా: రవి ఈరోజు అన్నం తిన్నాడు..." : lang === "hi" ? "उदा: रवि ने आज खिचड़ी खाई..." : "e.g. Ravi ate khichdi today..."} />
        <div className="samples">
          <span className="hint">{t("samples", lang)}:</span>
          {SAMPLES[lang].map((s, i) => <button key={i} className="chip" onClick={() => useSample(s)}>#{i + 1}</button>)}
        </div>

        {note.trim() && (
          <div className="leaves">
            <div className="leaves-head">
              <strong>What leaves this device</strong>
              <span className="pill">{maskedCount} item{maskedCount === 1 ? "" : "s"} masked on-device</span>
            </div>
            <p className="mono">{masked.text}</p>
            <p className="hint">+ pseudonymous id <code>{child.pid}</code>, age {child.ageMonths} months, sex {child.sex}. No name, no parent details.</p>
          </div>
        )}

        <div className="row between gap wrap">
          <label className="toggle"><input type="checkbox" checked={simulateOffline} onChange={(e) => setSimulateOffline(e.target.checked)} /> Simulate no network</label>
          <button className="primary" onClick={submit} disabled={busy || !note.trim()}>{busy ? "…" : t("send", lang)}</button>
        </div>
      </section>

      {record && engine && (
        <section className="card">
          <div className="row between wrap gap">
            <h2>{t("record", lang)}</h2>
            <span className={`engine ${engine.kind}`}>
              {engine.label}{engine.model_id ? ` · ${engine.model_id}` : ""}{engine.latency_ms ? ` · ${(engine.latency_ms / 1000).toFixed(1)}s` : ""}
            </span>
          </div>
          {fallbackReason && <p className="hint warn">Used the offline fallback because: {fallbackReason}. Results are rougher; the worker confirms before saving.</p>}
          <dl className="facts">
            <dt>{t("foods", lang)}</dt>
            <dd>{record.foods.length ? record.foods.map((f) => <span key={f} className="chip static">{f}</span>) : <em>{t("notSpoken", lang)}</em>}</dd>
            <dt>{t("weight", lang)}</dt>
            <dd>{record.weight_kg != null ? `${record.weight_kg} kg` : <em>{t("notSpoken", lang)}</em>}</dd>
            <dt>{t("height", lang)}</dt>
            <dd>{record.height_cm != null ? `${record.height_cm} cm` : <em>{t("notSpoken", lang)}</em>}</dd>
            <dt>{t("observations", lang)}</dt>
            <dd>
              <ul className="obs">
                {record.observations.map((o, i) => (
                  <li key={i}><span className={`dom ${o.domain}`}>{DOMAIN_LABEL[o.domain][lang]}</span> {lang === "en" ? o.text_en : o.text_local}
                    {lang !== "en" && <span className="hint"> ({o.text_en})</span>}</li>
                ))}
              </ul>
            </dd>
          </dl>
          <p className="hint">Measurements appear only if they were actually said. Growth status (WHO z-scores) is added once weight and height are recorded.</p>
        </section>
      )}

      {record && activity && (
        <section className="card">
          <h2>{t("activity", lang)}</h2>
          <p className="activity"><span className={`dom ${activity.domain}`}>{DOMAIN_LABEL[activity.domain][lang]}</span> {activity.text[lang]}</p>
          <div className="row gap wrap">
            <button className={`choice do ${decision?.kind === "do" ? "on" : ""}`} onClick={() => setDecision({ kind: "do", activityId: activity.id })}>✓ {t("do", lang)}</button>
            <button className="choice change" onClick={() => { setActivityIdx((i) => i + 1); setDecision(null); }}>↻ {t("change", lang)}</button>
            <button className={`choice skip ${decision?.kind === "skip" ? "on" : ""}`} onClick={() => setDecision({ kind: "skip", activityId: activity.id })}>✕ {t("skip", lang)}</button>
          </div>
          <p className="hint">The worker always decides. Suggestions come from a small activity library matched to the observed domain and the child's age.</p>
        </section>
      )}

      {record && (
        <section className="card">
          <h2>{t("parent", lang)}</h2>
          {!parentMsg && <button className="primary" onClick={writeParent} disabled={parentBusy}>{parentBusy ? "…" : t("makeMsg", lang)}</button>}
          {parentErr && <p className="hint warn">{parentErr}</p>}
          {parentMsg && (
            <div className="parent-msg">
              <p className="bubble">{parentMsg.message}</p>
              <p className="bubble tip">💡 {parentMsg.tip}</p>
              <p className="hint">The model wrote “&lt;CHILD&gt;”. The name “{displayName}” was put back on this device. {parentMsg.notice}</p>
              <span className="engine cloud">Cloud LLM · Amazon Bedrock · guardrail checked · {(parentMsg.ms / 1000).toFixed(1)}s</span>
            </div>
          )}
        </section>
      )}
    </div>
  );
}
