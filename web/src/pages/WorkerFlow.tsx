import { useEffect, useMemo, useRef, useState } from "react";
import { DEMO_CHILDREN, rosterFor, type DemoChild, type Growth, type HistoryEntry } from "../data/children";
import {
  ApiError, connectDots, extractObservation, parentMessage,
  type ConnectDotsResponse, type Domain, type Engine, type Lang, type ObservationRecord,
} from "../lib/api";
import { deidentify, reidentify } from "../lib/deidentify";
import { offlineParse } from "../lib/offlineParser";
import { speechSupported, startDictation } from "../lib/speech";
import { activitiesFor } from "../lib/activities";
import { DOMAIN_LABEL, LANG_LABEL, SAMPLES, t } from "../lib/i18n";
import GrowthPanel, { BAND_INFO } from "../components/GrowthPanel";

type Decision = "do" | "skip" | null;
interface Plan {
  kind: "cloud" | "offline";
  options: { text: string; domain: Domain | null }[];   // [suggestion, ...alternatives]
  why?: string;
  patterns: ConnectDotsResponse["patterns"];
  ms?: number;
  model?: string;
  reason?: string;
}

function ageLabel(m: number) {
  return `${Math.floor(m / 12)}y ${m % 12}m`;
}

function reasonOf(e: unknown) {
  if (!(e instanceof ApiError)) return "error";
  if (e.message === "simulated_offline") return "offline (simulated)";
  if (e.status === 503) return "cloud model unavailable";
  return e.status ? `HTTP ${e.status}` : "no network";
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
  const [todayGrowth, setTodayGrowth] = useState<Growth | null>(null);
  const [engine, setEngine] = useState<Engine | null>(null);
  const [fallbackReason, setFallbackReason] = useState<string | null>(null);

  const [planBusy, setPlanBusy] = useState(false);
  const [plan, setPlan] = useState<Plan | null>(null);
  const [optIdx, setOptIdx] = useState(0);
  const [decision, setDecision] = useState<Decision>(null);

  const [parentBusy, setParentBusy] = useState(false);
  const [parentMsg, setParentMsg] = useState<{ message: string; tip: string; notice: string; ms: number } | null>(null);
  const [parentErr, setParentErr] = useState<string | null>(null);

  const roster = useMemo(() => rosterFor(child), [child]);
  const masked = useMemo(() => deidentify(note, roster.childNames, roster.otherNames), [note, roster]);
  const maskedCount = Object.values(masked.counts).reduce((a, b) => a + b, 0);
  const displayName = child.names[lang];
  const growth = todayGrowth ?? child.growth;
  const growthSource = todayGrowth ? "From today's spoken measurements." : `From the last recorded visit (${child.lastWeightKg ?? "–"} kg, ${child.lastHeightCm ?? "–"} cm).`;

  const resetPlan = () => { setPlan(null); setOptIdx(0); setDecision(null); };
  useEffect(() => { // reset downstream state when inputs change
    setRecord(null); setEngine(null); setTodayGrowth(null); setParentMsg(null); setFallbackReason(null); resetPlan();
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
    setBusy(true); setParentMsg(null); setFallbackReason(null); setTodayGrowth(null); resetPlan();
    try {
      if (simulateOffline) throw new ApiError(0, "simulated_offline");
      const { data, ms } = await extractObservation(masked.text, lang, { pid: child.pid, age_months: child.ageMonths, sex: child.sex });
      setRecord(data.record);
      setTodayGrowth(data.growth);
      setEngine({ kind: "cloud", label: "Cloud LLM · Amazon Bedrock", model_id: data.engine.model_id, latency_ms: ms });
    } catch (e) {
      setRecord(offlineParse(note));
      setEngine({ kind: "offline", label: "Offline rule-based fallback (keyword matching, no AI)" });
      setFallbackReason(reasonOf(e));
    } finally {
      setBusy(false);
    }
  };

  // History (oldest first) + today's de-identified record as the last entry.
  const history: HistoryEntry[] = useMemo(() => {
    const past = [...child.history].sort((a, b) => b.days_ago - a.days_ago)
      .map((h) => ({ ...h, observation: deidentify(h.observation, roster.childNames, roster.otherNames).text }));
    if (!record) return past;
    const today = record.observations.map((o) => o.text_en).join("; ");
    return [...past, { days_ago: 0, foods: record.foods, observation: today || "-", domain: record.primary_domain ?? "LANGUAGE_COGNITIVE" }];
  }, [child, record, roster]);

  const offlinePlan = (reason: string): Plan => ({
    kind: "offline", reason, patterns: [],
    options: activitiesFor(record?.primary_domain ?? null, child.ageMonths).slice(0, 3).map((a) => ({ text: a.text[lang], domain: a.domain })),
  });

  const findPatterns = async () => {
    setPlanBusy(true); resetPlan();
    try {
      if (simulateOffline) throw new ApiError(0, "simulated_offline");
      const g = growth ? { waz: growth.waz, haz: growth.haz, whz: growth.whz } : undefined;
      const { data, ms } = await connectDots(lang, { age_months: child.ageMonths, sex: child.sex }, history, g);
      setPlan({
        kind: "cloud", patterns: data.patterns, why: data.suggestion.why, ms, model: data.engine.model_id,
        options: [{ text: data.suggestion.activity, domain: data.suggestion.domain },
          ...data.alternatives.map((a) => ({ text: a, domain: null }))],
      });
    } catch (e) {
      setPlan(offlinePlan(reasonOf(e)));
    } finally {
      setPlanBusy(false);
    }
  };

  const option = plan?.options.length ? plan.options[optIdx % plan.options.length] : null;

  const writeParent = async () => {
    if (!record) return;
    setParentBusy(true); setParentErr(null);
    try {
      const { data, ms } = await parentMessage(lang, {
        age_months: child.ageMonths, sex: child.sex, foods: record.foods,
        observations: record.observations.map((o) => o.text_en),
        growth_status: growth?.overall ?? "unknown",
        activity: decision === "do" && option ? option.text : undefined,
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
          {DEMO_CHILDREN.map((c) => {
            const info = BAND_INFO[c.growth?.overall === "needs_review" ? "moderate_low" : c.growth ? "normal" : "unknown"];
            return (
              <button key={c.pid} className={`kid ${c.pid === child.pid ? "on" : ""}`} onClick={() => setChild(c)} aria-pressed={c.pid === child.pid}>
                <span className="kid-name">{c.names[lang]}</span>
                <span className="kid-meta">{c.sex === "F" ? "♀" : "♂"} · {ageLabel(c.ageMonths)}</span>
                <span className={`kid-status status ${info.cls}`}>
                  <span aria-hidden>{info.icon}</span> {c.growth?.overall === "needs_review" ? "Review growth" : c.growth ? "Growth normal" : "Not measured"}
                </span>
              </button>
            );
          })}
        </div>
      </section>

      <section className="card">
        <h2>{t("speak", lang)}</h2>
        <div className="row gap wrap">
          <button className={`mic ${listening ? "live" : ""}`} onClick={toggleMic} disabled={!speechSupported()}
            aria-pressed={listening}>
            <span className="mic-dot" aria-hidden /> {listening ? t("stop", lang) : t("mic", lang)}
          </button>
          {!speechSupported() && <span className="hint">Voice input needs Chrome or Edge. You can type instead.</span>}
          {micError && <span className="hint warn">{micError}</span>}
        </div>
        <textarea value={note} onChange={(e) => setNote(e.target.value)} rows={4} maxLength={1500} aria-label="Observation note"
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
                  <li key={i}><span className={`dom ${o.domain}`}>{DOMAIN_LABEL[o.domain][lang]}</span> {reidentify(lang === "en" ? o.text_en : o.text_local, displayName)}
                    {lang !== "en" && <span className="hint"> ({reidentify(o.text_en, displayName)})</span>}</li>
                ))}
              </ul>
            </dd>
          </dl>
          <p className="hint">Measurements appear only if they were actually said.</p>
        </section>
      )}

      {growth && (
        <section className="card">
          <h2>{t("growth", lang)}</h2>
          <GrowthPanel growth={growth} source={growthSource} />
        </section>
      )}

      {record && (
        <section className="card">
          <h2>{t("activity", lang)}</h2>
          <details className="history">
            <summary>{history.length} entries used ({history.length - 1} past visits + today), de-identified</summary>
            <ol>
              {history.map((h, i) => (
                <li key={i}><span className="hint">{h.days_ago === 0 ? "today" : `${h.days_ago} days ago`} · </span>{reidentify(h.observation, displayName)}
                  {h.foods.length > 0 && <span className="hint"> · ate {h.foods.join(", ")}</span>}</li>
              ))}
            </ol>
          </details>
          {!plan && <button className="primary" onClick={findPatterns} disabled={planBusy}>{planBusy ? "…" : t("findPatterns", lang)}</button>}

          {plan && (
            <>
              <div className="row between wrap gap">
                <span />
                <span className={`engine ${plan.kind}`}>
                  {plan.kind === "cloud" ? `Cloud LLM · Amazon Bedrock · ${plan.model} · ${((plan.ms ?? 0) / 1000).toFixed(1)}s` : "Offline activity library (no AI)"}
                </span>
              </div>
              {plan.reason && <p className="hint warn">Cloud unavailable ({plan.reason}). No pattern finding offline; showing activities from the local library for this domain and age.</p>}
              {plan.patterns.length > 0 && (
                <ul className="patterns">
                  {plan.patterns.map((p, i) => (
                    <li key={i}>{reidentify(p.summary, displayName)} <span className="evidence">evidence {p.evidence.map((n) => `#${n}`).join(", ")}</span></li>
                  ))}
                </ul>
              )}
              {option && (
                <div className="suggest">
                  <h3>{t("suggestion", lang)} {plan.options.length > 1 && <span className="hint">({(optIdx % plan.options.length) + 1} of {plan.options.length})</span>}</h3>
                  <p className="activity">{option.domain && <span className={`dom ${option.domain}`}>{DOMAIN_LABEL[option.domain][lang]}</span>} {reidentify(option.text, displayName)}</p>
                  {optIdx % plan.options.length === 0 && plan.why && <p className="hint">Why: {reidentify(plan.why, displayName)}</p>}
                  <div className="row gap wrap">
                    <button className={`choice do ${decision === "do" ? "on" : ""}`} aria-pressed={decision === "do"} onClick={() => setDecision("do")}>✓ {t("do", lang)}</button>
                    <button className="choice change" disabled={plan.options.length < 2} onClick={() => { setOptIdx((i) => i + 1); setDecision(null); }}>↻ {t("change", lang)}</button>
                    <button className={`choice skip ${decision === "skip" ? "on" : ""}`} aria-pressed={decision === "skip"} onClick={() => setDecision("skip")}>✕ {t("skip", lang)}</button>
                  </div>
                </div>
              )}
              <p className="hint">The worker always decides. Patterns must cite the numbered entries above; any the model cannot back with evidence are dropped by the server.</p>
            </>
          )}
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
